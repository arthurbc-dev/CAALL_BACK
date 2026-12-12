# Firebase Push no CAAL — credenciais e integração com qualquer interface

Este documento cobre duas coisas: **como obter as credenciais do Firebase** e **o que qualquer front-end precisa fazer** para receber as notificações que o backend dispara.

O backend usa o **Firebase Admin SDK** para enviar. O front-end usa o **Firebase SDK** apenas para gerar o token do dispositivo. Os dois precisam apontar para o **mesmo projeto** do Firebase.

---

## 1. Visão geral do fluxo

```
   Responsável                      Assistido
       │                                │
       │ 1. app gera o token FCM        │
       │ 2. cadastro envia fcmToken     │
       │                                │ 3. cadastro envia o CPF do responsável
       ▼                                ▼
  ┌─────────────────────────────────────────────┐
  │  Backend CAAL                               │
  │  - vincula assistido → responsável (por CPF)│
  │  - congela o token do responsável no vínculo│
  └─────────────────────────────────────────────┘
                    │
      4. assistido chama POST /api/v1/mensagens
                    ▼
             Firebase Cloud Messaging
                    │
                    ▼
  5. push chega no responsável
  6. app lê data.assistidoId e busca o card
     em GET /api/v1/usuarios/{id}/saude
```

---

## 2. Credenciais no Firebase

### 2.1 Projeto

Console: <https://console.firebase.google.com>

- Use um projeto existente ou **Adicionar projeto**.
- O **`project_id`** é a chave de tudo. Backend e front-end precisam usar o mesmo.

> Se o backend e o front-end apontarem para projetos diferentes, o FCM aceita o envio mas a entrega falha com `SENDER_ID_MISMATCH`.

### 2.2 Credencial do backend (service account)

É o que o CAAL usa para autenticar no Google e poder enviar.

1. Console → ⚙️ **Configurações do projeto** → aba **Contas de serviço**.
2. **Gerar nova chave privada** → **Gerar chave**.
3. Um arquivo `.json` é baixado.

O arquivo contém (entre outras chaves):

```json
{
  "type": "service_account",
  "project_id": "seu-projeto",
  "private_key_id": "...",
  "private_key": "-----BEGIN PRIVATE KEY-----\n...",
  "client_email": "firebase-adminsdk-xxxxx@seu-projeto.iam.gserviceaccount.com",
  "token_uri": "https://oauth2.googleapis.com/token"
}
```

**Regras:**
- É uma **chave privada**. Nunca commitar, nunca colar em issue/chat.
- Guarde fora do repositório, por exemplo em `~/.secrets/firebase-service-account.json`.
- Se vazar: Console → Contas de serviço → apagar a chave e gerar outra.
- O `CAAL` já ignora `firebase-service-account.json` no `.gitignore`, mas o caminho recomendado é mantê-lo fora da pasta do projeto.

### 2.3 Configuração do app web (front-end)

Usada pelo JavaScript para inicializar o SDK e gerar o token.

1. Console → ⚙️ **Configurações do projeto** → aba **Geral**.
2. Seção **Seus apps** → se não houver app Web, **Adicionar app** → ícone `</>`.
3. Copie o bloco de configuração:

```js
const firebaseConfig = {
  apiKey: "AIza...",
  authDomain: "seu-projeto.firebaseapp.com",
  projectId: "seu-projeto",
  storageBucket: "seu-projeto.appspot.com",
  messagingSenderId: "123456789012",
  appId: "1:123456789012:web:abcdef123456"
};
```

Atenção: `apiKey` **não é segredo**; ela é pública por design e pode ficar no front. Quem autentica o envio é a service account do backend.

### 2.4 Chave VAPID (necessária para Web Push)

Sem ela o navegador recusa a inscrição com `The provided applicationServerKey is not valid`.

1. Console → ⚙️ **Configurações do projeto** → aba **Cloud Messaging**.
2. Seção **Configuração do Web Push** (ou "Certificados do Web Push").
3. **Gerar par de chaves**.
4. Copie a **chave pública**.

Formato: começa com `B`, tem **87 caracteres**, alfabeto `A-Z a-z 0-9 - _`. Exemplo do formato:

```
BEl62iUYgUivxIkv69yViEuiBIa-Ib9-SkvMeAtA3LFgDzkrxZJjSgSnfckjBJuBkr3qBUYIHBQFLXYp5Nksh8U
```

Validar antes de usar (console do navegador):

```js
const k = 'SUA_CHAVE';
const pad = '='.repeat((4 - k.length % 4) % 4);
const raw = atob((k + pad).replace(/-/g, '+').replace(/_/g, '/'));
console.log('bytes:', raw.length, 'primeiro byte:', raw.charCodeAt(0));
// esperado: bytes: 65  primeiro byte: 4
```

### 2.5 Android / iOS

Se a interface for mobile:

- **Android**: Console → Configurações do projeto → Seus apps → **Adicionar app** → Android. Baixe o `google-services.json` e coloque em `app/`. O token vem de `FirebaseMessaging.getInstance().getToken()`.
- **iOS**: adicione o app iOS, baixe o `GoogleService-Info.plist`, ative **Push Notifications** e **Background Modes → Remote notifications** no Xcode. O token vem de `Messaging.messaging().token`.

Nos dois casos, o token gerado é o mesmo tipo de string que o backend espera.

---

## 3. Configurar o backend

### 3.1 Variáveis de ambiente

| Variável | Obrigatória | Para quê |
|---|---|---|
| `JWT_SECRET` | sim | assinatura dos tokens de login (mínimo 32 caracteres) |
| `FIREBASE_CREDENTIALS` | para push | caminho **absoluto** do JSON da service account |
| `SPRING_DATASOURCE_URL` / `USERNAME` / `PASSWORD` | conforme ambiente | conexão com o Postgres |

`application.properties` já lê:

```properties
firebase.credentials=${FIREBASE_CREDENTIALS:}
```

O `:` no final é um valor padrão vazio: **sem a variável a aplicação sobe**, apenas com push desabilitado (o endpoint responde `503`).

### 3.2 Rodar

```bash
export JWT_SECRET="uma-chave-com-pelo-menos-32-caracteres"
export FIREBASE_CREDENTIALS="$HOME/.secrets/firebase-service-account.json"
./mvnw spring-boot:run
```

Sinais no log:

| Log | Significado |
|---|---|
| `Started CaalAplicacao` sem aviso | Firebase inicializado ✔ |
| `WARN ... FIREBASE_CREDENTIALS ausente: notificacoes push desabilitadas` | variável não definida → push responde 503 |
| `ERROR ... Falha ao inicializar o Firebase` | caminho errado, JSON inválido ou chave revogada |

### 3.3 Docker

No `docker-compose.yaml`, acrescente ao serviço da aplicação:

```yaml
    environment:
      JWT_SECRET: ${JWT_SECRET}
      FIREBASE_CREDENTIALS: /run/secrets/firebase-service-account.json
    volumes:
      - ${HOME}/.secrets/firebase-service-account.json:/run/secrets/firebase-service-account.json:ro
```

O volume é somente leitura e o arquivo nunca entra na imagem.

Atenção à permissão: o processo dentro do container roda como usuário `spring` (não-root). O arquivo montado precisa ser **legível por ele** (`chmod 644`, ou montar com `:ro` e dono compatível). Com `chmod 600` do seu usuário do host, o container recebe `Permission denied` e o log mostra `Falha ao inicializar o Firebase`.

---

## 4. Conectar qualquer interface

### 4.1 Contrato REST

Base: `http://localhost:8081`

| Método | Rota | Auth | Corpo | Resposta |
|---|---|---|---|---|
| POST | `/api/auth/login` | pública | `{"username","password"}` | `200 {"token","type":"Bearer"}` |
| POST | `/api/v1/usuarios/cadastro` | pública | ver 4.2 | `201 {"id","usuario"}` |
| PUT | `/api/v1/usuarios/{id}/ditionary` | JWT | `{"ditionary"}` | `204` |
| POST | `/api/v1/mensagens` | JWT | `{"mensagem"}` | `202 {"messageId"}` |
| GET | `/api/v1/usuarios/{id}/saude` | JWT | — | `200` card de saúde |

Todas as rotas com JWT esperam `Authorization: Bearer <token>`. O ID do usuário **nunca** é aceito no corpo para decidir permissão — ele vem do token.

### 4.2 Cadastro: o ponto do vínculo

**Responsável** (usuário comum; é dele que sai o token):

```json
{
  "nome": "Maria",
  "dataNascimento": "01/01/1980",
  "genero": "FEMININO",
  "telefone": "11999998888",
  "usuario": "maria",
  "senha": "123456",
  "cpf": "11111111111",
  "fcmToken": "<TOKEN GERADO PELO APP DA MARIA>"
}
```

**Assistido** (aponta o responsável pelo CPF):

```json
{
  "nome": "João",
  "dataNascimento": "01/01/2000",
  "genero": "MASCULINO",
  "telefone": "11977776666",
  "usuario": "joao",
  "senha": "123456",
  "cpf": "22222222222",
  "fcmToken": "<TOKEN DO APP DO JOÃO>",
  "responsavel": { "nome": "Maria", "cpf": "11111111111", "telefone": "11999998888" },
  "tipoSanguineo": "O_POSITIVO",
  "condicaoSaude": "Asma",
  "alergias": "Dipirona",
  "medicamentos": "Bombinha"
}
```

Regras do backend:

- O CPF do bloco `responsavel` é procurado em `tb_dados_pessoais.cpf`.
- **Encontrado** → grava o vínculo e **copia o `fcm_token` atual do responsável**.
- **Não encontrado** → grava só o contato (`nome`/`cpf`/`telefone`); não há push.
- O token é **congelado no vínculo**. Se o responsável trocar de aparelho, o vínculo precisa ser refeito (ou o token atualizado no banco).

### 4.3 O que o front precisa implementar

1. **Gerar o token** depois do login, com o Firebase inicializado pelo `firebaseConfig` do projeto.
2. **Enviar o token** no campo `fcmToken` do cadastro (ou em uma futura rota de atualização).
3. **Exibir a notificação**:
   - Web com aba em foco: `messaging.onMessage(...)`.
   - Web com aba fechada/em segundo plano: service worker.
   - Android em background: o sistema exibe sozinho.
4. **Ao tocar na notificação**, ler `data.assistidoId` e chamar `GET /api/v1/usuarios/{assistidoId}/saude` com o JWT do responsável para montar o card.

### 4.4 Payload que chega no dispositivo

```json
{
  "notification": {
    "title": "Mensagem de<login do assistido>",
    "body": "Eu quero água"
  },
  "data": {
    "assistidoId": "2",
    "tipo": "mensagem de"
  }
}
```

- `notification` é o que o sistema operacional desenha.
- `data` é para a lógica do app; o card **não** viaja no push (os três campos de saúde estourariam o limite de 4 KB do FCM).

> Observação: hoje o título e o `tipo` saem sem o espaço (`"Mensagem de" + login`). Se o app for comparar `tipo`, combine o valor antes de publicar.

### 4.5 Exemplo mínimo — Web

`index.html`:

```html
<script src="https://www.gstatic.com/firebasejs/12.5.0/firebase-app-compat.js"></script>
<script src="https://www.gstatic.com/firebasejs/12.5.0/firebase-messaging-compat.js"></script>
<script>
  firebase.initializeApp({
    apiKey: "AIza...",
    authDomain: "seu-projeto.firebaseapp.com",
    projectId: "seu-projeto",
    messagingSenderId: "123456789012",
    appId: "1:123456789012:web:abcdef123456"
  });

  async function gerarToken() {
    const permissao = await Notification.requestPermission();
    if (permissao !== 'granted') throw new Error('Permissão negada');

    const reg = await navigator.serviceWorker.register('/firebase-messaging-sw.js');
    const messaging = firebase.messaging();

    messaging.onMessage(p => {
      new Notification(p.notification.title, { body: p.notification.body });
    });

    return messaging.getToken({
      vapidKey: 'SUA_CHAVE_VAPID_PUBLICA',
      serviceWorkerRegistration: reg
    });
  }
</script>
```

`firebase-messaging-sw.js` (na **raiz** do site):

```js
importScripts('https://www.gstatic.com/firebasejs/12.5.0/firebase-app-compat.js');
importScripts('https://www.gstatic.com/firebasejs/12.5.0/firebase-messaging-compat.js');

firebase.initializeApp({
  apiKey: "AIza...",
  authDomain: "seu-projeto.firebaseapp.com",
  projectId: "seu-projeto",
  messagingSenderId: "123456789012",
  appId: "1:123456789012:web:abcdef123456"
});

firebase.messaging();
```

Requisitos do navegador:
- **HTTPS** ou `localhost` (web push exige origem segura).
- O service worker precisa estar na raiz (`/firebase-messaging-sw.js`), não em subpasta.
- A permissão só pode ser pedida após um clique do usuário.

### 4.6 Exemplo mínimo — Android

```kotlin
FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
    if (task.isSuccessful) {
        val token = task.result          // enviar no campo fcmToken do cadastro
    }
}
```

No `AndroidManifest.xml`, o serviço que estende `FirebaseMessagingService` recebe o `data` mesmo em background.

---

## 5. Teste de ponta a ponta

### 5.1 Sem Firebase (valida só o backend)

```bash
curl -X POST localhost:8081/api/v1/mensagens \
  -H "Authorization: Bearer $TOKEN_DO_ASSISTIDO" \
  -H 'Content-Type: application/json' \
  -d '{"mensagem":"Eu quero água"}'
# esperado: 503 (Firebase desabilitado) — significa que vínculo e token foram encontrados
```

### 5.2 Com Firebase

1. Suba o backend com `FIREBASE_CREDENTIALS` apontando para o JSON.
2. Gere o token no app do responsável.
3. Cadastre o responsável com esse token.
4. Cadastre o assistido com o CPF do responsável.
5. Logue como assistido e chame `POST /api/v1/mensagens`.
6. Esperado: `202 {"messageId":"projects/.../messages/..."}` e a notificação no aparelho.
7. Com o JWT do responsável:

```bash
curl localhost:8081/api/v1/usuarios/2/saude -H "Authorization: Bearer $TOKEN_RESPONSAVEL"
```

Esperado:

```json
{"nome":"João","tipoSanguineo":"O_POSITIVO","condicaoSaude":"Asma","alergias":"Dipirona","medicamentos":"Bombinha"}
```

---

## 6. Diagnóstico

| Sintoma | Causa provável | Ação |
|---|---|---|
| `503 Service Unavailable` no envio | `FIREBASE_CREDENTIALS` ausente ou inválida | conferir o log de boot e o caminho do JSON |
| `502` com `UNREGISTERED` | token morto (app reinstalado, dados limpos, troca de aparelho) | atualizar o token do vínculo |
| `502` com `SENDER_ID_MISMATCH` | front e backend em projetos diferentes | alinhar o `project_id` |
| `502` com `INVALID_ARGUMENT` | token malformado/vazio | conferir o que foi salvo em `fcm_token` |
| `404` no envio | assistido sem linha em `tb_responsavel` | o cadastro não tinha o bloco `responsavel` |
| `422` no envio | vínculo existe, mas `fcm_token` está vazio | o CPF do responsável não correspondia a um usuário cadastrado, ou ele não tinha token |
| `The provided applicationServerKey is not valid` | chave VAPID ausente/errada | regerar no Console e validar os 65 bytes |
| Token não aparece no navegador | service worker antigo em cache | Application → Service Workers → Unregister + hard refresh |
| Notificação chega mas o card não aparece | app não leu `data.assistidoId` ou chamou o endpoint sem JWT | verificar o handler do push |

---

## 7. Segurança e operação

- **Service account** = credencial de servidor. Nunca no front, nunca no Git, nunca em log.
- **`apiKey` e VAPID** = públicos por design. Podem ficar no front.
- **Token FCM** identifica um dispositivo. Trate como dado pessoal: não exponha em listagens.
- **Token rotaciona.** O backend congela o token no vínculo; se o responsável trocar de aparelho, o push para de chegar até o vínculo ser refeito. Uma rota de "atualizar token" resolve isso no futuro.
- **Sem garantia de entrega.** `messageId` significa "aceito pelo FCM", não "exibido". Aparelho offline guarda a mensagem por até ~4 semanas (padrão).
- **Sem histórico.** O backend não grava as mensagens enviadas; se o push falhar, não há reenvio.

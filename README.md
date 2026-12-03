# Despertador HPS com IA

Controle de jornada e ponto, com **assistente de IA offline**, alerta visual silencioso e temas. 100% local, sem servidor.

> Made by **Evangelista P. Silva**

## Recursos
- Relógio em tempo real, dias ativos da semana e painel de **próximo ponto** com contagem regressiva e barra de progresso.
- Lista editável de horários (nome, hora, ativar/desativar, adicionar, excluir).
- Histórico do dia com status (no horário / antes / após), copiar e limpar.
- **Alerta em tela cheia** piscando, sem som, com vibração — e modo tela bloqueada (notificação + anti-suspensão).
- **Assistente IA offline**: resumo do dia, banco de horas, "quanto falta", registrar ponto, e troca de tema — por texto ou voz.
- Exportar horários para o alarme/calendário do sistema (`.ics`).
- PWA: instala no Android pelo "Adicionar à tela inicial".

## Como instalar no Android
1. Acesse a versão publicada (GitHub Pages) pelo Chrome do celular.
2. Menu do Chrome → **Instalar app** (ou **Adicionar à tela inicial**).
3. Pronto: abre em tela cheia, com ícone e funciona offline.

## Rodar localmente
Basta abrir o `index.html` num navegador. Para o modo PWA/offline completo, sirva por HTTP:
```bash
python3 -m http.server 8080
# abra http://localhost:8080
```

## Tecnologias
HTML + Tailwind (CDN) + JavaScript puro, Service Worker e Web App Manifest. Sem back-end.

## App Android (Play Store)
A pasta `android/` tem a versão nativa para Android (pacote `com.evangelistapsilva.despertador`):
- `android/preparar_web.py` monta a página offline (Tailwind compilado, ícones e fontes locais) a partir do `index.html`.
- `android/android.js` troca os recursos do navegador pelos do Android: alarme do sistema na hora exata (mesmo com o app fechado), alerta em tela cheia na tela bloqueada, vibração, voz e tela acesa.
- O GitHub Actions (`.github/workflows/android.yml`) gera o APK e o `.aab` assinados e deixa o `.aab` no ramo `loja`.
- Política de privacidade: https://evangelistabrasil.github.io/despertador-hps/privacidade.html

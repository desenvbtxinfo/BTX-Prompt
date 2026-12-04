# BTX Prompt Plus
Teleprompter para Android (7.0+) que grava a sua voz ou o seu vídeo enquanto você lê.

- **Áudio:** gravação de voz em quatro níveis de qualidade (AAC ou WAV).
- **Vídeo:** a câmera (frontal ou traseira) aparece atrás do texto, que rola por cima da imagem
  para você ler olhando para a lente. O texto fica só na tela e **não entra no vídeo**.
  Grava em MP4 (H.264 + AAC) em HD 720p ou Full HD 1080p, com pausa, e os vídeos podem ser
  assistidos, compartilhados ou salvos no celular pelo botão Gravações.
  Em Ajustes dá para escolher a câmera e o quanto escurecer a imagem atrás do texto.
  A tela fica travada na orientação em que a gravação começou.

Compilar: `sh build.sh` (dependências no topo do script). No GitHub, o workflow
`.github/workflows/apk.yml` compila o APK a cada push.

**Assinatura:** guarde `btx.keystore` em local privado e não o envie ao repositório.
Para atualizar o app instalado sem desinstalar, o novo APK precisa da mesma chave.
Para assinar com ela, informe a senha na variável `BTX_KS_PASS`.
Sem o arquivo, o script gera uma chave temporária de teste.

**GitHub Actions com a sua chave:** em Settings > Secrets and variables > Actions, crie
`BTX_KEYSTORE_BASE64` (o conteúdo de `base64 -w0 btx.keystore`) e `BTX_KS_PASS` (a senha).
Assim todo APK do workflow sai com a mesma assinatura e atualiza o app instalado.

**Aviso "Enviar app para verificação" do Play Protect:** aparece em APKs instalados fora da
Play Store cuja assinatura o Google ainda não conhece. Assinar sempre com a mesma chave evita
que cada build pareça um app novo; na primeira instalação, toque em "Enviar app para
verificação" (ou "Instalar mesmo assim"). Para o aviso sumir de vez, registre o pacote
`br.com.btx.prompt` e a chave no Android Developer Console (verificação de desenvolvedor,
obrigatória no Brasil desde 30/09/2026; há a opção gratuita de distribuição limitada a 50 aparelhos).

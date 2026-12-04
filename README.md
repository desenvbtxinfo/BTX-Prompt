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
Sem o arquivo (como no GitHub Actions), o script gera uma chave temporária de teste.

# BTX Prompt
Teleprompter para Android (7.0+) com gravação de voz em quatro níveis de qualidade.

Compilar: `sh build.sh` (dependências no topo do script). No GitHub, o workflow
`.github/workflows/apk.yml` compila o APK a cada push.

**Assinatura:** guarde `btx.keystore` em local privado e não o envie ao repositório.
Para atualizar o app instalado sem desinstalar, o novo APK precisa da mesma chave.
Para assinar com ela, informe a senha na variável `BTX_KS_PASS`.
Sem o arquivo (como no GitHub Actions), o script gera uma chave temporária de teste.

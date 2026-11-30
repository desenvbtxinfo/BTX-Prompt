# BTX Prompt

Teleprompter para Android com gravação de voz.

## Recursos

- Biblioteca para criar, editar e guardar roteiros
- Rolagem automática com velocidade ajustável, após contagem regressiva
- Ajuste do tamanho da letra e opção de espelhar o texto
- Gravação com pausa
- Ouvir, compartilhar, salvar cópia e excluir gravações

| Qualidade | Formato |
|---|---|
| Básica | AAC 48 kbps, 22,05 kHz |
| Média | AAC 96 kbps, 44,1 kHz |
| Alta | AAC 192 kbps, 48 kHz |
| Estúdio | WAV 16 bits, 48 kHz |

As gravações são em mono. **Requisitos:** Android 7.0 ou mais novo.

## Baixar o APK

1. Entre na sua conta do GitHub e abra a aba [Actions](https://github.com/desenvbtxinfo/BTX-Prompt/actions).
2. Abra a execução concluída mais recente da branch `main`.
3. Em **Artifacts**, baixe `BTX-Prompt`, extraia o ZIP e abra o APK no celular.

Os artefatos do GitHub Actions expiram. Se não houver nenhum disponível, é preciso gerar o APK novamente.

O APK gerado pelo GitHub Actions usa uma chave temporária de teste. Para instalar uma nova versão, pode ser preciso desinstalar a anterior. **Antes disso, salve uma cópia das gravações e dos roteiros.**

## Compilar

No Ubuntu 24.04, rode `sh build.sh` (as dependências estão no topo do script).

## Assinatura

Guarde `btx.keystore` em local privado e não o envie ao repositório.
Para atualizar o app instalado sem desinstalar, o novo APK precisa da mesma chave.
Para assinar com ela, informe a senha na variável `BTX_KS_PASS`.
Sem o arquivo (como no GitHub Actions), o script gera uma chave temporária de teste.

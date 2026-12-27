<p align="center"><img src="docs/banner.svg" width="100%" alt="BTX Prompt"></p>

<p align="center"><strong>BTX Prompt v1.3</strong><br>
Android 7.0+ &nbsp; · &nbsp; Microfone &nbsp; · &nbsp; Java</p>

<p align="center">
  <a href="https://github.com/desenvbtxinfo/BTX-Prompt/actions/workflows/apk.yml"><img src="https://github.com/desenvbtxinfo/BTX-Prompt/actions/workflows/apk.yml/badge.svg?branch=main" alt="Build do APK"></a>
  <a href="https://github.com/desenvbtxinfo/BTX-Prompt/commits/main"><img src="https://img.shields.io/github/last-commit/desenvbtxinfo/BTX-Prompt?label=atualizado&labelColor=161D25&color=FFB020&style=flat" alt="Último commit"></a>
  <a href="https://github.com/desenvbtxinfo/BTX-Prompt"><img src="https://img.shields.io/github/stars/desenvbtxinfo/BTX-Prompt?label=estrelas&labelColor=161D25&color=FFB020&style=flat" alt="Estrelas"></a>
</p>

<p align="center"><a href="#primeiros-passos">Primeiros passos</a> &nbsp; · &nbsp; <a href="#novidades-da-v13">Novidades da v1.3</a> &nbsp; · &nbsp; <a href="#funções">Funções</a> &nbsp; · &nbsp; <a href="#compilar">Compilar</a></p>

<p align="center"><strong><a href="https://github.com/desenvbtxinfo/BTX-Prompt/actions/workflows/apk.yml">Baixar o APK</a></strong></p>

Teleprompter com rolagem automática que grava a sua voz enquanto você lê, com biblioteca de scripts.

|  | O que você precisa |
| --- | --- |
| **Celular** | Android 7.0 ou mais novo |
| **Microfone** | Permissão pedida pelo app |
| **Internet** | Só para baixar o APK; o app não pede acesso à rede |

## Primeiros passos

1. Entre na sua conta do GitHub e abra o **[build do APK](../../actions/workflows/apk.yml)**.
2. Abra a execução mais recente com o selo verde e, em **Artifacts**, baixe `BTX-Prompt`. O GitHub guarda o arquivo por tempo limitado (90 dias por padrão).
3. Extraia o ZIP, copie o APK para o celular e instale, permitindo apps de fontes desconhecidas.
4. Toque em **Scripts**, crie o roteiro, toque em **Usar** e depois no botão vermelho.

**Atualizando:** o APK gerado no GitHub usa uma chave temporária. Para instalar outra versão é preciso desinstalar a anterior, o que apaga scripts e gravações. Salve uma cópia dos áudios antes.

## Novidades da v1.3

- Biblioteca de scripts
- Gravação de voz junto com o teleprompter

## Funções

- Contagem regressiva antes de gravar e opção de pausar
- Ajuste de velocidade da rolagem e tamanho da letra
- Texto espelhado, para vidro de teleprompter
- Ouvir, compartilhar, salvar cópia e excluir gravações

| Qualidade | Formato | Tamanho aproximado |
| --- | --- | --- |
| Básica | AAC 48 kbps · 22,05 kHz | 0,4 MB/min |
| Média | AAC 96 kbps · 44,1 kHz | 0,7 MB/min |
| Alta | AAC 192 kbps · 48 kHz | 1,4 MB/min |
| Estúdio | WAV 16 bits · 48 kHz | 5,8 MB/min |

## Compilar

No Ubuntu 24.04, rode `sh build.sh` (as dependências estão no topo do script). No GitHub, o [workflow](.github/workflows/apk.yml) compila o APK a cada push.

**Assinatura:** guarde o `btx.keystore` em local privado e não o envie ao repositório. Para atualizar o app instalado sem desinstalar, o novo APK precisa da mesma chave; informe a senha na variável `BTX_KS_PASS`. Sem o arquivo, o script gera uma chave temporária de teste.

## Contribuir

| O que você quer fazer? | Onde ir |
| --- | --- |
| Relatar um erro | [Abrir uma issue](https://github.com/desenvbtxinfo/BTX-Prompt/issues/new) |
| Sugerir uma função | [Abrir uma issue](https://github.com/desenvbtxinfo/BTX-Prompt/issues/new) |
| Ver o código | [Arquivos](https://github.com/desenvbtxinfo/BTX-Prompt/tree/main) · [Histórico](https://github.com/desenvbtxinfo/BTX-Prompt/commits/main) |

## Licença e avisos

App da linha BTX. As gravações ficam no próprio aparelho até você compartilhar ou salvar uma cópia.

Este repositório ainda não tem um arquivo de licença.

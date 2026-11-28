# Maré de Vidro

Jogo de dedução social em português do Brasil para Android 7.0 ou posterior. Um jogador humano divide a estação submarina Náutilo com quatro a oito bots, com seis por padrão. O jogo roda inteiramente no aparelho e o APK não solicita permissões.

**[Baixar o APK de teste](dist/mare-de-vidro.apk)**

## Como jogar

- Escolha **Técnico**, **Infiltrado** ou **Sorteio** e inicie o turno.
- Arraste o direcional ou toque no piso da estação para se mover. Os botões de ação ficam disponíveis ao se aproximar dos respectivos alvos.
- Como técnico, ajude a estabilizar os seis painéis ou afaste o infiltrado no Conselho. Os painéis têm sequências de pulso, ajuste de ondas e travas de pressão.
- Como infiltrado, isole participantes e sabote a iluminação ou a pressão. A vitória vem quando restam dois trajes ativos ou a pressão crítica esgota o tempo de reparo.
- Relate um vestígio próximo ou convoque uma chamada pelo console central do Rádio, uma vez por partida. No Conselho, leia os depoimentos, aponte uma suspeita se quiser e vote ou se abstenha.
- Se seu traje for afastado, você pode acompanhar o resto da partida como observador. Em **Fim do turno**, escolha **Novo turno** para jogar de novo.

## Compilação local

Use Bash, JDK 17 ou 21, Python 3, `zip`, Android SDK Platform 36 e Build-Tools 35.0.0. Defina `JAVA_HOME` e `ANDROID_SDK_ROOT` se as ferramentas estiverem fora da configuração padrão.

```bash
./scripts/test-rules.sh
./scripts/build-apk.sh
adb install -r dist/mare-de-vidro.apk
```

O script atualiza `dist/mare-de-vidro.apk` após compilar e verificar a assinatura. Na primeira compilação, ele cria uma identidade de assinatura em `${XDG_DATA_HOME:-$HOME/.local/share}/mare-de-vidro/signing`. Preserve o arquivo `mare-de-vidro.p12` e sua senha fora do Git. Use o mesmo par de arquivos nas atualizações para instalar sobre a versão anterior. A variável `MARE_SIGNING_DIR` permite indicar outro diretório privado. Incremente `versionCode` no manifesto ao preparar uma nova versão.

O modo offline, as regras e a IA são independentes da compilação. A primeira versão tem um mapa, um infiltrado por partida e diálogos de Conselho por opções. As preferências ficam salvas no aparelho. Uma partida em andamento termina se o Android encerrar o processo.

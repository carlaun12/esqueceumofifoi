# Esqueceu mo fi foi?

App para organizar qualquer compra, de frutas a peças de computador. O domínio e a interface em Compose são compartilhados entre Android e desktop; cada plataforma tem seu módulo e seus próprios dados.

## Baixar beta

Baixe o APK Android ou o AppImage Linux x86_64 na [versão beta](https://github.com/carlaun12/esqueceumofifoi/releases/tag/v0.1.0-beta.1). É uma versão de testes, offline, com dados independentes entre Android e Linux e sem sincronização.

- Android 8.0 ou superior (módulo `:app`).
- Linux por AppImage (módulo `:desktop`, Compose for Desktop).

## Experimentar no Android

O APK de desenvolvimento compilado fica em `app/build/outputs/apk/debug/app-debug.apk`. Copie para seu Android e abra o arquivo para instalar. O app começa com listas e itens demonstrativos.

- Crie listas pelo botão no cabeçalho ou pelo `+` ao lado das listas.
- Adicione um item usando apenas o nome; quantidade começa em 1.
- Toque no item para editar quantidade, unidade, preço, observação e link, ou excluí-lo.
- Marque a caixa para mover para Comprados. Desmarque nessa aba para devolver à lista.
- Use as listas e a busca para filtrar itens. O resumo considera a lista selecionada, independentemente da busca.
- Preços são unitários, em reais, e aceitam vírgula decimal. Itens sem preço são identificados separadamente.

## Experimentar no Linux (AppImage)

O AppImage já gerado pode ser executado diretamente, sem instalar Java:

```bash
chmod +x dist/Esqueceu-mo-fi-foi-x86_64.AppImage   # apenas se ainda não estiver executável
./dist/Esqueceu-mo-fi-foi-x86_64.AppImage
```

Os comandos a seguir são para desenvolvimento e empacotamento.

```bash
./gradlew :desktop:run                  # janela desktop em desenvolvimento
./gradlew :desktop:test                 # testes JUnit4 e Compose desktop
./gradlew :desktop:createDistributable  # desktop/build/compose/binaries/main/app/EsqueceuMoFiFoi
APPIMAGETOOL=/caminho/para/appimagetool scripts/package-linux.sh
chmod +x dist/Esqueceu-mo-fi-foi-x86_64.AppImage
./dist/Esqueceu-mo-fi-foi-x86_64.AppImage
```

O build usa JDK 17: o script usa o `JAVA_HOME` do chamador ou `/usr/lib/jvm/java-17-openjdk`, se existir. O usuário final não precisa de JDK nem de `JAVA_HOME`, pois o runtime é embutido na distribuição.

O `appimagetool` não é baixado nem instalado pelo script. Baixe o binário oficial em <https://github.com/AppImage/appimagetool/releases> e informe o caminho em `APPIMAGETOOL`. Opcionalmente defina `APPIMAGE_RUNTIME` com o runtime oficial baixado para incluir `--runtime-file`. Nada é publicado ou enviado para fora da máquina.

O AppImage ainda depende das bibliotecas básicas do sistema gráfico (X11 e afins); não há promessa de funcionar em todas as distros. O empacotamento foi executado e gerou `dist/Esqueceu-mo-fi-foi-x86_64.AppImage` (aproximadamente 81 MiB), que foi executado em Arch Linux x86_64 com Hyprland, com a interface visual confirmada. O `/proc` mostrou a `libjvm.so` carregada de `/tmp/.mount_.../usr/lib/runtime/lib/server/libjvm.so`, mesmo com `JAVA_HOME` apontando para um caminho inexistente, confirmando o runtime embutido. Os 6 testes desktop passaram (5 de persistência e 1 de UI ao adicionar item). Esses resultados foram verificados nesse ambiente; outras distros não foram testadas.

## Dados

- Android: preferências privadas do app.
- Linux: `$XDG_DATA_HOME/esqueceu-mo-fi-foi/shopping.json` ou `~/.local/share/esqueceu-mo-fi-foi/shopping.json`.

Os dados são independentes entre Android e Linux, sem sincronização, conta ou servidor. O link é armazenado como referência textual. Esta versão não inclui compartilhamento nem comparação de lojas.

## Abrir e compilar

Abra esta pasta no Android Studio. Configure um JDK 17 e SDK Android 36. O `local.properties`, ignorado pelo Git, aponta para o SDK desta máquina; ajuste-o em outro computador.

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew :app:assembleDebug
JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew :app:testDebugUnitTest :app:lintDebug
```

A prévia Compose `ShoppingPreview` em `ShoppingPreview.kt` permite visualizar a tela inicial no Android Studio. Para execução, use um emulador ou aparelho Android. As versões de Gradle, Kotlin e Compose foram fixadas para aproveitar a cadeia de ferramentas disponível.

## Estrutura

- `Shopping.kt`: itens, listas, validação e valores monetários em centavos.
- `ShoppingStore.kt`: persistência local em JSON; dados inválidos são preservados e geram aviso na abertura.
- `ShoppingUi.kt`: tela principal, filtros e formulários.
- `ShoppingTest.kt`: limites de entrada, arredondamento e totais.
- `:desktop`: módulo Compose for Desktop com `DesktopShoppingStore` e testes em `desktop/src/test/kotlin/com/esqueceu/app`.
- `packaging/linux`: `AppRun`, entrada `esqueceu.desktop` e ícone `esqueceu.svg`.
- `scripts/package-linux.sh`: monta o AppDir e gera `dist/Esqueceu-mo-fi-foi-x86_64.AppImage`.

O protótipo Android foi validado no Samsung Galaxy A54 (SM-A546E), com o fluxo completo funcionando no app; o APK foi recompilado e os 5 testes unitários e o Lint passaram sem erros. O empacotamento Linux e os testes desktop foram executados em Arch Linux x86_64 com Hyprland, conforme detalhado na seção do AppImage; outras distros não foram testadas.

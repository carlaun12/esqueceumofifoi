# Esqueceu mo fi foi?

App para organizar qualquer compra, de frutas a peças de computador. O domínio e a interface em Compose são compartilhados entre Android e desktop; cada plataforma tem seu módulo e armazenamento local, com sincronização pela LAN na beta 0.2.0.

## Baixar beta

Baixe o APK Android ou o AppImage Linux x86_64 na [versão beta](https://github.com/carlaun12/esqueceumofifoi/releases/tag/v0.1.0-beta.1). É uma versão de testes, offline, com dados independentes entre Android e Linux e sem sincronização. A sincronização LAN descrita abaixo pertence a uma versão em desenvolvimento (`0.2.0-beta.1`) compilada e instalada localmente para testes, ainda sem release publicada.

- Android 8.0 ou superior (módulo `:app`).
- Linux por AppImage (módulo `:desktop`, Compose for Desktop).

## Experimentar no Android

O APK de desenvolvimento compilado fica em `app/build/outputs/apk/debug/app-debug.apk`. Copie para seu Android e abra o arquivo para instalar. O app começa com listas e itens demonstrativos.

- Crie listas pelo botão no cabeçalho ou pelo `+` ao lado das listas.
- Adicione um item usando apenas o nome; quantidade começa em 1.
- Toque no item para editar quantidade, unidade, preço, observação e link, ou excluí-lo.
- Marque a caixa para mover para Comprados. Desmarque nessa aba para devolver à lista.
- Use as listas e a busca para filtrar itens. O resumo considera a lista selecionada, independentemente da busca.
- O botão de lua/sol no cabeçalho alterna entre tema claro e escuro, no Android e no Linux. A escolha fica salva neste aparelho; antes da primeira escolha, o app segue o tema do sistema quando disponível.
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

O `appimagetool` não é baixado nem instalado pelo script. Baixe o binário oficial em <https://github.com/AppImage/appimagetool/releases> e informe o caminho em `APPIMAGETOOL`. Opcionalmente defina `APPIMAGE_RUNTIME` com o runtime oficial baixado para incluir `--runtime-file`. O empacotamento inclui o launcher `bin/java` do JDK 17 dentro do runtime para opções de linha de comando sem interface, como `--help`. Nada é publicado ou enviado para fora da máquina.

O AppImage ainda depende das bibliotecas básicas do sistema gráfico (X11 e afins); não há promessa de funcionar em todas as distros. O empacotamento foi executado e gerou `dist/Esqueceu-mo-fi-foi-x86_64.AppImage` (aproximadamente 81 MiB), que foi executado em Arch Linux x86_64 com Hyprland, com a interface visual confirmada. O `/proc` mostrou a `libjvm.so` carregada de `/tmp/.mount_.../usr/lib/runtime/lib/server/libjvm.so`, mesmo com `JAVA_HOME` apontando para um caminho inexistente, confirmando o runtime embutido. Na validação original da beta 0.1.0, os 6 testes desktop passaram (5 de persistência e 1 de UI ao adicionar item). Esses resultados foram verificados nesse ambiente; outras distros não foram testadas.

## Sincronização LAN manual por sessão (versão em desenvolvimento)

A sincronização liga o Android e o Linux na mesma rede local, sem conta, sem servidor externo e sem internet. Nada sobe automaticamente: o PC abre e edita as listas offline e só começa a ouvir a rede quando você toca em `Sincronizar`. O código de pareamento é novo a cada sessão, mostrado apenas no PC, e precisa ser digitado no Android a cada sessão; a troca é autenticada pelo código antes de mesclar dados. A troca acontece direto entre os aparelhos, então funciona com a internet desligada.

### PC

Abra o app normalmente. As listas são editadas e gravadas offline em `sync-state.json` pelo mesmo repository local usado pelo host em processo. Ao abrir, o app não inicia serviço, rede nem descoberta mDNS.

- Toque em `Sincronizar` para gerar um código novo de sessão, abrir a escuta na rede local e mostrar o código.
- Toque em `Desligar` (na barra ou no diálogo) para fechar a escuta e invalidar o código. As listas continuam editáveis offline.
- Fechar o app também encerra a sessão e libera o lock do diretório.

Não há instalação de serviço systemd, auto-início, reinício automático nem argumento `--install-sync-service`.

### Android

Abra o app e toque em `Vincular PC` no cabeçalho para digitar o código da sessão mostrada no PC. O app só inicia o serviço de primeiro plano depois desse clique e de um código válido; o código e o vínculo ficam apenas em memória e não são retomados ao reabrir o app, por preferência, por boot ou por serviço sticky. No Android 13 ou superior a permissão de notificação é pedida depois do código válido; negar não derruba o serviço, que pode continuar em primeiro plano durante a sessão.

A sessão ativa mostra uma notificação com a ação `Desligar`. Desligar encerra o serviço, descarta o código e mantém as compras. Fechar a interface Android mantém a sessão ativa enquanto o serviço estiver ligado; após encerrar a sessão (ou Forçar parada), é necessário abrir o app e digitar um código novo.

### Merge e conflitos

- Listas diferentes dos dois aparelhos são mescladas.
- Itens são unidos por ID; itens não são agrupados pelo nome, então o mesmo nome em aparelhos diferentes continua sendo dois itens.
- Conflito no mesmo item resolve por last-write-wins com contador lógico e `deviceId`.
- Tombstones impedem que um snapshot antigo ressuscite um item apagado.
- Os dados originais são migrados com backup intacto: `shopping.json` no PC e a chave de preferências no Android. Os arquivos canônicos passam a ser `sync-state.json` no PC e o documento de sincronização no Android.
- Desligar mantém as compras e as listas continuam disponíveis offline; vincular um código novo não limpa as compras.

### Rede

Somente IPv4 privada da LAN é suportada; IPv6 (link-local e ULA) não foi validado. Enquanto a sessão manual está ligada, o anúncio usa multicast mDNS em UDP 5353. O host escolhe uma porta TCP no primeiro início e tenta reutilizá-la nas sessões seguintes; se ela estiver ocupada, escolhe outra e atualiza o anúncio. Se o router bloquear multicast, libere essas portas no firewall do router; o app não altera firewall. A troca usa envelopes AES-GCM autenticados pelo código da sessão; o código não é gravado em `host.json`.

### Por que serviço com notificação no Android

- [Uso de NSD no Android](https://developer.android.com/develop/connectivity/wifi/use-nsd)
- [Tipos de serviço em primeiro plano](https://developer.android.com/develop/background-work/services/fgs/service-types#connected-device)

O serviço de primeiro plano do tipo `connectedDevice` mantém a sessão manual ativa durante a troca e exibe uma notificação com a ação Desligar. Enquanto estiver ligado, mantém um bloqueio parcial de CPU para continuar com a tela apagada; isso aumenta o consumo de bateria. Desligar ou encerrar o serviço libera esse bloqueio. O serviço retorna `START_NOT_STICKY`, não há `BootReceiver` e não há retomada sem novo clique e código. Isso não garante troca imediata durante suspensão profunda: o [modo Doze do Android](https://developer.android.com/training/monitoring-device-state/doze-standby) pode suspender rede e CPU. Se o PC ficar indisponível na mesma sessão, o Android tenta renovar a descoberta a cada 30 segundos sem uma troca bem-sucedida; a recuperação pode levar alguns ciclos.

### Estado desta seção

A sincronização pertence à versão em desenvolvimento (`0.2.0-beta.1`) e ainda não tem release publicada. A seção "Baixar beta" continua apontando para `v0.1.0-beta.1`, que não sincroniza. Nesta versão o fluxo é exclusivamente manual por sessão; o pareamento em aparelho Android físico continua pendente. Validação local com JDK 17: 55 testes desktop e 5 testes Android passaram; o APK debug e o AppImage foram recompilados; a janela Linux abriu sem escuta de rede. O Lint Android terminou com 0 erros e 14 avisos usando Build Tools 36.0.0 temporário. Nada acessou dados reais nem instalou serviços.

## Dados

- Android: preferências privadas do app. Os dados de compras e o documento de sincronização são preservados; códigos de sessão antigos são descartados.
- Linux: diretório `$XDG_DATA_HOME/esqueceu-mo-fi-foi` ou `~/.local/share/esqueceu-mo-fi-foi`. A beta 0.2 usa `sync-state.json`; o legado `shopping.json` é preservado como backup. O arquivo privado `host.json` guarda a identidade local e a porta para reutilização, sem código de pareamento.

Na versão publicada (`0.1.0`) os dados são independentes entre Android e Linux, sem conta ou servidor. A sincronização LAN da seção acima é a versão em desenvolvimento. O link é armazenado como referência textual. Não há comparação de lojas.

## Abrir e compilar

Abra esta pasta no Android Studio. Configure um JDK 17 e SDK Android 36. O `local.properties`, ignorado pelo Git, aponta para o SDK desta máquina; ajuste-o em outro computador.

```bash
JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew :app:assembleDebug
JAVA_HOME=/usr/lib/jvm/java-17-openjdk ./gradlew :app:testDebugUnitTest :app:lintDebug
```

Os testes desktop rodam sem interface com JDK 17:

```bash
JAVA_TOOL_OPTIONS=-Djava.awt.headless=true ./gradlew :desktop:test
```

A prévia Compose `ShoppingPreview` em `ShoppingPreview.kt` permite visualizar a tela inicial no Android Studio. Para execução, use um emulador ou aparelho Android. As versões de Gradle, Kotlin e Compose foram fixadas para aproveitar a cadeia de ferramentas disponível.

## Estrutura

- `Shopping.kt`: itens, listas, validação e valores monetários em centavos.
- `ShoppingStore.kt`: persistência local em JSON; dados inválidos são preservados e geram aviso na abertura.
- `ShoppingUi.kt`: tela principal, filtros e formulários.
- `AndroidSyncUi.kt`: controles de sincronização LAN manual no Android (status, vincular código da sessão e desligar).
- `ShoppingTest.kt`: limites de entrada, arredondamento e totais.
- `:desktop`: módulo Compose for Desktop com `DesktopShoppingStore` e testes em `desktop/src/test/kotlin/com/esqueceu/app`.
- `packaging/linux`: `AppRun`, entrada `esqueceu.desktop` e ícone `esqueceu.svg`.
- `scripts/package-linux.sh`: monta o AppDir e gera `dist/Esqueceu-mo-fi-foi-x86_64.AppImage`.

O protótipo Android foi validado no Samsung Galaxy A54 (SM-A546E), com o fluxo completo funcionando no app; o APK foi recompilado e os 5 testes unitários e o Lint passaram sem erros. O empacotamento Linux e os testes desktop foram executados em Arch Linux x86_64 com Hyprland, conforme detalhado na seção do AppImage; outras distros não foram testadas.

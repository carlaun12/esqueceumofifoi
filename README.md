# Esqueceu mo fi foi?

App para organizar qualquer compra, de frutas a peças de computador. O domínio e a interface em Compose são compartilhados entre Android e desktop; cada plataforma tem seu módulo e armazenamento local, com sincronização pela LAN na beta 0.2.0.

## Baixar beta

Baixe o APK Android ou o AppImage Linux x86_64 na [versão beta](https://github.com/carlaun12/esqueceumofifoi/releases/tag/v0.1.0-beta.1). É uma versão de testes, offline, com dados independentes entre Android e Linux e sem sincronização. A sincronização LAN descrita abaixo pertence a uma versão em desenvolvimento (`0.2.0-beta.1`) compilada e instalada localmente para testes, ainda sem release publicada.

- Android 8.0 ou superior (módulo `:app`).
- Linux por AppImage (módulo `:desktop`, Compose for Desktop).

## Experimentar no Android

O APK de desenvolvimento compilado fica em `app/build/outputs/apk/debug/app-debug.apk`. Copie para seu Android e abra o arquivo para instalar. O app começa com listas e itens demonstrativos.

- Crie tags pelo botão no cabeçalho ou pelo `+` ao lado dos filtros.
- Adicione um item usando apenas o nome; quantidade começa em 1.
- Toque no item para editar tags, quantidade, unidade, preço, observação e link, ou excluí-lo.
- Marque a caixa para mover para Comprados. Desmarque nessa aba para voltar a A comprar.
- Um item pode ter nenhuma, uma ou várias tags. Use as tags e a busca para filtrar. O resumo considera a tag selecionada, independentemente da busca. Em **Tudo**, cada item conta uma vez.
- Abra a engrenagem no canto superior direito para alternar o tema escuro, no Android e no Linux. A escolha fica salva no aparelho. Antes da primeira escolha, o app segue o tema do sistema quando disponível.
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

O `appimagetool` não é baixado nem instalado pelo script. Baixe o binário oficial em <https://github.com/AppImage/appimagetool/releases> e informe o caminho em `APPIMAGETOOL`. Opcionalmente defina `APPIMAGE_RUNTIME` com o runtime oficial baixado para incluir `--runtime-file`. O empacotamento inclui o launcher `bin/java` do JDK 17 dentro do runtime para executar o serviço sem depender do launcher gráfico. Nada é publicado ou enviado para fora da máquina.

O AppImage ainda depende das bibliotecas básicas do sistema gráfico (X11 e afins); não há promessa de funcionar em todas as distros. O empacotamento foi executado e gerou `dist/Esqueceu-mo-fi-foi-x86_64.AppImage` (aproximadamente 81 MiB), que foi executado em Arch Linux x86_64 com Hyprland, com a interface visual confirmada. O `/proc` mostrou a `libjvm.so` carregada de `/tmp/.mount_.../usr/lib/runtime/lib/server/libjvm.so`, mesmo com `JAVA_HOME` apontando para um caminho inexistente, confirmando o runtime embutido. Na validação original da beta 0.1.0, os 6 testes desktop passaram (5 de persistência e 1 de UI ao adicionar item). Esses resultados foram verificados nesse ambiente; outras distros não foram testadas.

## Sincronização LAN (versão em desenvolvimento)

A sincronização liga o Android e o Linux na mesma rede local, sem conta, sem servidor externo e sem internet. O serviço Linux é o ponto de encontro e precisa estar ligado para trocar alterações com o Android. O código do PC é colado uma única vez; depois a descoberta é automática e não exige IP fixo. A troca acontece direto entre os aparelhos, então funciona com a internet desligada.

### PC

```bash
./dist/Esqueceu-mo-fi-foi-x86_64.AppImage --install-sync-service   # na raiz do projeto
./Esqueceu-mo-fi-foi-x86_64.AppImage --install-sync-service        # após baixar o AppImage
systemctl --user status esqueceu-sync.service
systemctl --user restart esqueceu-sync.service
systemctl --user disable --now esqueceu-sync.service
```

O serviço sobe no login do usuário, sem abrir janela. Sem login não há sincronização: `loginctl enable-linger $USER` é opcional e manual, e não foi executado aqui.

### Android

Abra o app e toque em `Vincular PC` no cabeçalho para colar o código do PC. O app passa a manter um serviço de primeiro plano com notificação do tipo `connectedDevice` e retoma a sincronização após reiniciar o aparelho. No Android 13 ou superior a permissão de notificação é pedida quando você ativa a sincronização; negar não derruba o serviço, que pode continuar em primeiro plano.

Fechar a interface Android mantém o serviço de sincronização com notificação. Após usar Forçar parada nas configurações do Android, é necessário abrir o app novamente para retomar.

### Merge e conflitos

- Tags diferentes dos dois aparelhos são mescladas. As listas de versões anteriores são convertidas em tags, preservando os vínculos dos itens. Atualize o Android e o serviço Linux para a versão com tags para sincronizar entre eles.
- Itens são unidos por ID; itens não são agrupados pelo nome, então o mesmo nome em aparelhos diferentes continua sendo dois itens.
- Conflito no mesmo item resolve por last-write-wins com contador lógico e `deviceId`.
- Tombstones impedem que um snapshot antigo ressuscite um item apagado.
- Os dados originais são migrados com backup intacto: `shopping.json` no PC e a chave de preferências no Android. Os arquivos canônicos passam a ser `sync-state.json` no PC e o documento de sincronização no Android.
- Pausar mantém as compras e o código; vincular um código novo não limpa as compras.

### Rede

Somente IPv4 privada da LAN é suportada; IPv6 (link-local e ULA) não foi validado. O autodiscovery usa multicast mDNS em UDP 5353. O serviço escolhe uma porta TCP no primeiro início e tenta reutilizá-la nos próximos; se ela estiver ocupada, escolhe outra e atualiza o anúncio. Se o router bloquear multicast, libere essas portas no firewall do router; o app não altera firewall.

### Por que serviço com notificação

- [Uso de NSD no Android](https://developer.android.com/develop/connectivity/wifi/use-nsd)
- [Tipos de serviço em primeiro plano](https://developer.android.com/develop/background-work/services/fgs/service-types#connected-device)

O serviço de primeiro plano do tipo `connectedDevice` mantém a sincronização independente da interface e exibe uma notificação com a ação Pausar. Enquanto estiver ligado, mantém um bloqueio parcial de CPU para continuar com a tela apagada; isso aumenta o consumo de bateria. Pausar ou encerrar o serviço libera esse bloqueio. Isso não garante troca imediata durante suspensão profunda: o [modo Doze do Android](https://developer.android.com/training/monitoring-device-state/doze-standby) pode suspender rede e CPU. Não foram alteradas as configurações de bateria do Samsung. Se o PC ficar indisponível, o Android tenta renovar a descoberta a cada 30 segundos sem uma troca bem-sucedida; a recuperação pode levar alguns ciclos.

### Estado desta seção

A sincronização pertence à versão em desenvolvimento (`0.2.0-beta.1`) e ainda não tem release publicada. A seção "Baixar beta" continua apontando para `v0.1.0-beta.1`, que não sincroniza. Validação local: 48 testes desktop e 5 testes unitários Android passaram; o Lint Android terminou sem erros (10 avisos). O APK foi atualizado no Samsung Galaxy A54, Android 16/API 36, preservando os dados existentes. Foram verificadas descoberta NSD, pareamento, edição PC → Android com a interface fechada, edição offline no Android e convergência após reconectar. Na validação final com interface e tela Android apagadas, a alteração do PC chegou em 8,7 segundos após reiniciar o serviço Linux. A parada do serviço terminou sem falha. Excluir os itens de teste e reenviar um snapshot antigo não ressuscitou itens; os dados originais dos dois aparelhos foram conferidos após a limpeza. Pausar e Retomar na interface Android foram testados, incluindo liberação e nova aquisição do bloqueio parcial de CPU. O AppImage foi executado como serviço sem janela, com JVM embutida, requisições criptografadas, arquivos privados e persistência após reinício. Reinício completo do telefone e operação prolongada em Doze não foram testados.

## Dados

- Android: preferências privadas do app por padrão. Em **Configurações**, ative **Usar banco no armazenamento externo** para usar o SQLite `esqueceumofofoi/database.db` na raiz do armazenamento compartilhado (por exemplo, `/storage/emulated/0/esqueceumofofoi/database.db`). O Android pede acesso ao armazenamento. Se o banco já existir, o app abre os dados do arquivo sem regravá-lo. Se o arquivo estiver ausente, o app cria o banco com as compras atuais. Ao desligar a opção, o app mescla os dados das compras nas preferências privadas e mantém o arquivo externo. A chave de pareamento fica nas preferências privadas.
- Linux: diretório `$XDG_DATA_HOME/esqueceu-mo-fi-foi` ou `~/.local/share/esqueceu-mo-fi-foi`. A beta 0.2 usa `sync-state.json`; o legado `shopping.json` é preservado. O arquivo privado `host.json` contém o código de pareamento e não deve ser publicado.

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

### APK Android assinado

Mantenha o keystore `release.p12` e o arquivo `signing.properties` em `~/.config/esqueceu-mo-fi-foi/`. O keystore usa o alias `esqueceu-release` e o arquivo de propriedades contém a senha em `storePassword`. Guarde uma cópia privada dos dois arquivos para usar a mesma chave em futuros builds ou em outro computador.

Com os dois arquivos configurados, `./gradlew :app:assembleRelease` gera o APK assinado em `app/build/outputs/apk/release/app-release.apk`. Para distribuir uma nova versão, aumente o `versionCode` e use a mesma chave. Só o certificado público ou sua impressão digital podem ser compartilhados. Mantenha o keystore e a senha fora do Git.

## Estrutura

- `Shopping.kt`: itens, listas, validação e valores monetários em centavos.
- `ShoppingStore.kt`: persistência local em JSON; dados inválidos são preservados e geram aviso na abertura.
- `ShoppingUi.kt`: tela principal, filtros e formulários.
- `AndroidSyncUi.kt`: controles de sincronização LAN no Android (status, vincular, pausar e retomar).
- `ShoppingTest.kt`: limites de entrada, arredondamento e totais.
- `:desktop`: módulo Compose for Desktop com `DesktopShoppingStore` e testes em `desktop/src/test/kotlin/com/esqueceu/app`.
- `packaging/linux`: `AppRun`, entrada `esqueceu.desktop` e ícone `esqueceu.svg`.
- `scripts/package-linux.sh`: monta o AppDir e gera `dist/Esqueceu-mo-fi-foi-x86_64.AppImage`.

O protótipo Android foi validado no Samsung Galaxy A54 (SM-A546E), com o fluxo completo funcionando no app; o APK foi recompilado e os 5 testes unitários e o Lint passaram sem erros. O empacotamento Linux e os testes desktop foram executados em Arch Linux x86_64 com Hyprland, conforme detalhado na seção do AppImage; outras distros não foram testadas.

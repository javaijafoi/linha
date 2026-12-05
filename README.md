# Linha — launcher Android em linha do tempo

Launcher minimalista para o Poco X6 (HyperOS, Android 15/16). Kotlin + Jetpack Compose, `minSdk 29`, `targetSdk 35`.

## O que tem (v0.6.0)
- **Sensação tátil e transições físicas**: índice A–Z arrastável na gaveta com onda/zoom e bolha ativa, swipe de notificações que acompanha o dedo, transições `spring` entre telas/abas/`↑ agora`, troca de mês/semana por arraste lateral, hápticos sutis configuráveis, ponto vivo no `agora` e fade discreto nas bordas da timeline.
- **Faixa de 7 dias + Mini-calendário mensal expansível**: navegue pelos próximos dias na faixa superior (no lugar da faixa de clima), ou expanda o mês completo tocando na data / ícone de calendário para navegar entre meses.
- **Scroll infinito na timeline + botão `↑ agora`**: carregue os próximos dias progressivamente (até 90 dias) com sincronia automática na faixa do topo e pílula flutuante para voltar ao presente com 1 toque; tocar em um compromisso abre direto o evento na agenda.
- **Busca de apps e contatos na gaveta**: pesquise pessoas junto com os apps com atalhos diretos para Ligar e WhatsApp, além de abas **Favoritos**, **Mais abertos**, **Recentes** e **Todos**.
- **Gestos configuráveis na Home e na Gaveta**: defina o que cada direção faz (ex.: arrastar da direita para a esquerda abre o Google/Discover, para baixo abre notificações).
- **Assistente de configuração inicial (Wizard)**: escolha cores/fundo, marque seus **apps favoritos**, selecione **quais agendas** exibir com **prévia ao vivo dos próximos 14 dias** e siga o guia do HyperOS.
- **Agenda Microsoft / Outlook**: sincronize via app Outlook ou cole um link `.ics` (Outlook web / Microsoft 365) com suporte a fusos Windows e recorrências.
- **Home em linha do tempo**: notificações anteriores acima do `agora` (com expansão do `+N anteriores`), depois eventos da agenda selecionada, avisos de clima e o próximo alarme. Amanhã aparece à noite (ou sempre, se escolhido).
- **Clima via Open-Meteo** (sem conta), com localização aproximada ou São Paulo como padrão.
- **Notificações**: tocar expande (responder, abrir, silenciar app, dispensar), deslizar para a esquerda dispensa com acompanhamento fluido.
- **Deslizar para a direita**: abre o app do Google (Discover), um painel próprio de notícias por RSS, ou nada.
- **Segurar** na home (ou tocar no ícone discreto de engrenagem) abre os **Ajustes** com prévia ao vivo, opções táteis/visuais e seletor de agendas.

- **Uma versão só**, sem serviço de acessibilidade e sem `QUERY_ALL_PACKAGES`, para o HyperOS/Play Protect não bloquear a instalação.
- **Atualização pelo próprio app**: o Linha procura a última versão em GitHub Releases, avisa na home e em Ajustes → Atualizações, baixa o APK e abre o instalador.
- **APK pequeno** (~3 MB, R8) e **chave de release própria** em `.signing/` (fora do git). Desde a 0.10.3 a chave "Linha" substituiu a antiga "Android Debug" com rotação do APK Signature Scheme v3, então quem tem versão antiga atualiza por cima, sem desinstalar.
- **Fontes empacotadas**: Inter, Space Grotesk, JetBrains Mono e Newsreader.

## Compilar
Precisa do Android SDK (platform 35, build-tools 35) e acesso a `dl.google.com` / `maven.google.com`.

```bash
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew testReleaseUnitTest assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
# Assinado com a chave de .signing/release.properties + lineage (tarefa rotateReleaseSignature).
# Sem esse arquivo o release sai sem assinatura (app-release-unsigned.apk).
```

## Estrutura
- `data/Settings.kt` — todas as opções e persistência
- `data/Apps.kt` — lista de apps, contagem de aberturas, busca
- `data/Sources.kt` — agendas (`CalendarContract`), alarme, clima (Open-Meteo), notícias (RSS)
- `data/IcsParser.kt` — parser ICS (Microsoft/Outlook webcal, fusos Windows, RRULE/EXDATE)
- `data/Notifs.kt` — leitura de notificações (`NotificationListenerService`) e expansão do painel de status
- `ui/Timeline.kt` — regras da linha do tempo
- `ui/WizardScreen.kt` — assistente de configuração inicial
- `ui/CalendarPicker.kt` — seletor de agendas com prévia ao vivo dos próximos 14 dias
- `ui/HomeScreen.kt`, `ui/DrawerScreen.kt`, `ui/NewsScreen.kt`, `ui/SettingsScreen.kt`
- `Configurador da home.html` — protótipo interativo web usado como referência visual

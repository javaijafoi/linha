# Como instalar o Linha no Poco X6 (HyperOS / Android 15+)

## 1. Instalar o APK
1. Copie `linha-0.2.1.apk` para a pasta **Download** do celular (ou instale via `adb install -r linha-0.2.1.apk`).
2. Abra o **Gerenciador de arquivos** no Poco e toque no APK.
3. Se o **Play Protect** mostrar *"App bloqueado por segurança"* ou *"Pega dados sensíveis"*:
   - Toque em **Mais detalhes** → **Instalar mesmo assim**.
   - Se a opção não aparecer, abra a **Play Store** → sua foto → **Play Protect** → engrenagem → desligue temporariamente **Verificar apps** durante a instalação e ligue novamente depois.

## 2. Liberar Acesso às Notificações no HyperOS
No Android 13+/HyperOS, o desbloqueio só aparece depois de tentar ligar a permissão uma primeira vez:
1. Vá em **Configurações** → **Proteção de privacidade** → **Permissões especiais** → **Acesso a notificações**, toque em **Linha** e tente ativar. Quando aparecer *"Configuração restrita"*, toque em **OK**.
2. Abra **Configurações** → **Apps** → **Gerenciar apps** → **Linha** (ou use o botão **Abrir Info do App** dentro do próprio Linha).
3. **Role até o final da tela** (em algumas versões fica no menu `⋮` no canto superior direito) e toque em **Permitir configurações restritas**, confirmando sua digital ou PIN.
4. Volte em **Acesso a notificações** e ligue a chave do **Linha**.

### Atalho pelo cabo USB (PC)
Com a Depuração USB ligada no aparelho, você pode liberar direto pelo computador:
```bash
adb shell appops set dev.javaijafoi.linha ACCESS_RESTRICTED_SETTINGS allow
adb shell cmd notification allow_listener dev.javaijafoi.linha/dev.javaijafoi.linha.data.NotifListener
```

## 3. Escolher a agenda certa e os favoritos
- Na primeira abertura (ou em **Ajustes → Agendas exibidas**), o seletor de agendas mostra uma **prévia ao vivo dos próximos 14 dias** do que será puxado na linha do tempo e os primeiros eventos de cada agenda.
- Segure o dedo na tela inicial (ou toque na engrenagem no topo) para abrir os Ajustes completos.

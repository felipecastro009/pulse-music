# Build e instalação no Mac
Use terminal local. Verifique `command -v adb`, `java -version`, `echo "$ANDROID_HOME"`, `adb devices -l`. SDK geralmente ~/Library/Android/sdk; se adb faltar, procure platform-tools nesse SDK ou instale pelo SDK Manager / `brew install android-platform-tools`. Não alterar configuração global sem necessidade. No OPPO habilitar opções de desenvolvedor e depuração USB; desbloquear e aceitar chave RSA. Para Wi-Fi usar IP/portas exibidos no telefone com `adb pair IP:PORTA` e `adb connect IP:PORTA`; não adivinhar. Se houver múltiplos dispositivos, selecionar o OPPO após verificar modelo com `adb -s SERIAL shell getprop ro.product.model`. Nunca instalar em dispositivo ambíguo.
```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
adb devices -l
adb -s SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s SERIAL shell am start -n com.resonance.music/.MainActivity
adb -s SERIAL shell pidof com.resonance.music
adb -s SERIAL logcat -d -t 500
adb -s SERIAL exec-out screencap -p > prototype-screen.png
```
Substituir SERIAL e package/activity reais; não rodar literalmente placeholders. Usar APK path real, debug variant. Verificar sucesso install, activity launch, processo e erros do app no logcat; filtrar por PID/tag quando possível, não limpar logs do sistema. Rodar connectedDebugAndroidTest quando disponível. Corrigir e repetir. Se unauthorized: pedir confirmação RSA; offline: conferir conexão; signature mismatch: não desinstalar sem autorização; instalação bloqueada: solicitar confirmação no aparelho, não contornar segurança. Não fazer reset, root, alterar refresh rate ou configurações globais. Guardar APK, relatório e screenshots do próprio app; não capturar telas privadas. Se dispositivo ausente, entregar APK e reportar bloqueio.

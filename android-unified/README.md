# ANDRIK Unified для Honor 90

Исходники локального Android-приложения. База: сборка 96, пакет `com.andrikmetal.eyelocal.v8.preview`. Здесь нет APK, ключей подписи или паролей. Код контрольки и радио в эту папку не входит.

## Сборка

Нужны JDK 21, Gradle 8.10.2, Android SDK Platform 35 и Build-Tools 35.0.0. Укажи `ANDROID_HOME`, затем из этой папки:

```bash
export ORG_GRADLE_PROJECT_eyeExistingAppId=com.andrikmetal.eyelocal.v8.preview
export ORG_GRADLE_PROJECT_eyeNextVersionCode=96
bash eye/build.sh
```

Скрипт подготовит тестовый ролик из `sample.b64` и загрузит проверяемые по SHA-256 данные распознавания. Без переменных подписи результат будет неподписанным APK. Для обновления телефона сохраняй идентификатор приложения, используй прежний ключ подписи и повышай `versionCode`. Ключи и пароли не добавляй в Git.

Проверки, не требующие телефона: `bash eye/test-host.sh`. Изменения 96 и сценарий ручной проверки: [docs/96-RU.txt](docs/96-RU.txt).

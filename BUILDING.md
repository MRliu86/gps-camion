# Compilare GPS Camion

La build ufficiale è un APK Android (package `it.leonardagoro.gpscamion`,
minSdk 24, targetSdk 34) con interfaccia HTML/JavaScript in `assets/` e
parte nativa Java in `src/`.

## Prerequisiti

- JDK 17 o superiore (`JAVA_HOME`)
- Android SDK con `platforms/android-34` e build-tools 35.0.0
  (`ANDROID_SDK`)
- AndroidX Car App Library **1.7.0** (`androidx.car.app:app` e
  `androidx.car.app:app-projected` non richiesto) con le sue dipendenze
  runtime, da scaricare da Google Maven e mettere in `car-libs/`
  (cartella esclusa da git: i binari di terze parti non sono nel repo)
- Un tuo keystore di firma: `KEYSTORE`, `KEYSTORE_PASS`, `KEY_ALIAS`,
  `KEY_PASS` come variabili d'ambiente

## Build

```bash
export ANDROID_SDK=$HOME/Android/Sdk
export KEYSTORE=/percorso/tuo.keystore KEY_ALIAS=tuo-alias
read -s KEYSTORE_PASS; export KEYSTORE_PASS
read -s KEY_PASS; export KEY_PASS
./build.sh
```

Lo script produce `GPS-Camion-v0.4.apk` firmato con la tua chiave.
Un APK firmato con una chiave diversa non si installa sopra le release
ufficiali: disinstalla prima la versione precedente (perderai i dati
locali) oppure usa la stessa chiave delle release.

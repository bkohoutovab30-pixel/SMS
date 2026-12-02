# SMS – Android aplikace

Samostatná Android aplikace pro načtení exportu `SMS.text` z webové stránky a odeslání připravených zpráv.

## Co aplikace dělá
- Otevře soubor `SMS.text` (JSON obsah s příponou .text).
- Zobrazí text zprávy, počet příjemců a část seznamu.
- Před odesláním vyžádá oprávnění Androidu a ověří aktivní SIM v **fyzickém slotu 2**.
- Pokračuje pouze tehdy, pokud SIM ve slotu 2 rozpozná jako O2 (název operátora O2 nebo český MCC/MNC 230/02).
- Vždy zobrazí závěrečné potvrzení. Při nejednoznačné SIM se odeslání zastaví; nepřepíná na SIM 1.

## Vytvoření APK
Projekt otevři v Android Studiu přes složku `android-app`. Nech Android Studio dokončit synchronizaci Gradle a zvol **Build → Build Bundle(s) / APK(s) → Build APK(s)**. APK bude ve složce `app/build/outputs/apk/debug/`.

Alternativně workflow GitHub Actions sestaví debug APK při každém pushi změn v `android-app/` a nabídne jej jako artefakt běhu workflow.

## Důležité před prvním ostrým použitím
- Ověřit přímo na Samsungu Galaxy S23 FE, že Android vrací O2 jako aktivní SIM ve slotu 2.
- Vyzkoušet nejprve na vlastním testovacím čísle.
- Aplikace záměrně zastaví odesílání, pokud nelze slot a operátora jednoznačně ověřit.
- Stav „předáno telefonu“ neznamená potvrzené doručení SMS.
- Aplikace neposílá kontakty ani obsah zpráv na server; soubor se zpracovává lokálně v telefonu.

## Formát souboru
JSON verze 1 s poli `version`, `createdAt`, `message` a `recipients[]` obsahujícími `name`, `personalNumber` a `phone`.


Build workflow: `.github/workflows/android-apk.yml`.

APK build check update.

Java/Kotlin compile targets set to JVM 17.

O2 network code comparison adjusted for Android's numeric MNC value.

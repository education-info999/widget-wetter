#!/usr/bin/env bash
# Sicherheitsprüfung vor jeder Ausgabe. Aufruf: app/sicherheit.sh [fertige.apk]. Bricht bei jedem Fund ab.
set -uo pipefail
cd "$(dirname "$0")"; F=0
gut() { echo "OK    $1"; }; schlecht() { echo "FUND  $1"; F=1; }
nicht() { if grep -rnE "$2" ${3:-src AndroidManifest.xml res}; then schlecht "$1"; else gut "$1"; fi; }
# Rechte: nur diese, jedes weitere muss hier bewusst eingetragen werden
R=$(grep 'uses-permission' AndroidManifest.xml | grep -o 'permission\.[A-Z_]*' | sed 's/.*\.//' | sort | tr '\n' ' ')
[ "$R" = "ACCESS_BACKGROUND_LOCATION ACCESS_COARSE_LOCATION ACCESS_FINE_LOCATION INTERNET POST_NOTIFICATIONS RECEIVE_BOOT_COMPLETED " ] && gut "Rechte unverändert" || schlecht "Rechte: $R"
[ "$(grep -c 'exported="true"' AndroidManifest.xml)" = 1 ] && gut "von außen ist nur das App-Fenster erreichbar" || schlecht "exported"
for a in 'allowBackup="false"' 'usesCleartextTraffic="false"' 'taskAffinity=""' 'networkSecurityConfig' 'dataExtractionRules'; do grep -q "$a" AndroidManifest.xml && gut "$a" || schlecht "$a fehlt"; done
nicht "kein Testmodus" 'debuggable'
nicht "keine veränderbaren PendingIntents" 'FLAG_MUTABLE'
if grep -rnE 'PendingIntent\.get(Activity|Broadcast|Service)' src | grep -v 'FLAG_IMMUTABLE\|, f)'; then schlecht "PendingIntent ohne FLAG_IMMUTABLE"; else gut "alle PendingIntents unveränderlich"; fi
nicht "kein Browserfenster, kein Fremdcode, keine Befehle" 'WebView|DexClassLoader|PathClassLoader|Runtime\.getRuntime|ProcessBuilder|System\.load|ObjectInputStream|Class\.forName' src
nicht "TLS-Prüfung nicht abgeschaltet" 'TrustManager|HostnameVerifier|ALLOW_ALL|user" */>' 
nicht "keine Standortdaten im Protokoll" 'Log\.[a-z]\(.*(getLatitude|getLongitude|\.lat\b|\.lon\b|adresse[A-Z])' src
nicht "keine Fehlertexte im Protokoll" 'Log\.[a-z]\([^;]*" \+ e\)' src
nicht "keine weltlesbaren Dateien" 'MODE_WORLD|getExternal|Environment\.' src
if grep -rn 'openConnection' src | grep -v Netz.java; then schlecht "Netzzugriff an Netz.java vorbei"; else gut "Netzzugriff nur über die geprüfte Stelle"; fi
if grep -rnE 'new (org.json.)?JSON(Object|Array)\([a-z]' src | grep -v Netz.java | grep -vE 'JSONArray\(ids\)'; then schlecht "Daten an der geprüften Einlesestelle vorbei"; else gut "Daten werden nur an der geprüften Stelle eingelesen"; fi
H=$(grep -rhoE 'https?://[a-zA-Z0-9.-]+' src | sort -u | tr '\n' ' '); echo "      Adressen im Code: $H"
echo "$H" | grep -q 'http://' && schlecht "unverschlüsselte Adresse"
cd ..; if git ls-files | grep -iE '\.(pem|jks|keystore|p12|key|apk)$'; then schlecht "Schlüssel oder APK im Repo"; else gut "kein Schlüssel im Repo"; fi
if git grep -nE 'BEGIN [A-Z ]*PRIVATE KEY|gh[pousr]_[A-Za-z0-9]{30}|AIza[0-9A-Za-z_-]{30}' -- . ':!app/sicherheit.sh'; then schlecht "Geheimnis im Repo"; else gut "kein Geheimnis im Repo"; fi
if grep -rnE 'uses: ' .github | grep -vE '@[0-9a-f]{40}'; then schlecht "Baukasten-Schritt nicht festgenagelt"; else gut "alle Bau-Schritte auf feste Version genagelt"; fi
if [ -n "${1:-}" ]; then
  T=$(mktemp -d); unzip -qo "$1" -d $T; echo "      Inhalt: $(cd $T; find . -type f | wc -l) Dateien, $(ls $T/*.dex | wc -l) Codedatei"
  X=$(strings -n 8 $T/classes.dex | grep -oE 'https?://[a-zA-Z0-9.-]+' | sort -u | tr '\n' ' '); [ "$X" = "$H" ] && gut "Adressen in der fertigen App = Adressen im Quellcode" || schlecht "Adressen weichen ab: $X"
  if find $T -name '*.so' | grep .; then schlecht "fremder Maschinencode"; else gut "kein fremder Maschinencode"; fi
fi
[ $F = 0 ] && echo "ERGEBNIS: keine Funde" || { echo "ERGEBNIS: Funde, nicht ausgeben"; exit 1; }

# KI-Hinweis: Erstellt durch Backend mit Unterstützung von Claude Code (Anthropic)
#
# Image des Backends in zwei Stufen: Die erste baut das Jar mit dem Maven Wrapper, die zweite enthält nur noch die
# Java-Laufzeit und das Jar. Wer das Image baut, braucht deshalb weder Java noch Maven, nur Docker.
# Die Basis-Images sind über ihren Prüfwert auf einen festen Stand festgelegt; neue Stände schlägt Dependabot vor.

# ---- Stufe 1: bauen
FROM eclipse-temurin:25-jdk@sha256:eb239215d8ac266fa3bee3a79b24274dcfb53ce7e762d24d2147685435b1aaec AS build
WORKDIR /src
# Zuerst nur, was die Abhängigkeiten bestimmt: Solange sich pom.xml nicht ändert, nimmt Docker die heruntergeladenen
# Bibliotheken beim nächsten Bauen aus dem Zwischenspeicher.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -ntp -q dependency:go-offline
COPY src/ src/
# Ohne Tests: Sie brauchen selbst Docker (Testcontainers) und laufen in der CI und mit "./mvnw verify".
RUN ./mvnw -B -ntp -q -DskipTests package && cp target/geschenkemanager-*.jar /app.jar

# ---- Stufe 2: ausführen
FROM eclipse-temurin:25-jre@sha256:9d77fb5aea608a432ba5d27f56955e785b8f7f2f646672f702d1c662d4de556c
# eigener Benutzer ohne besondere Rechte statt root
# /app/bilder ist das Bildverzeichnis der Anwendung (geschenke.images.dir=bilder, ab dem Arbeitsverzeichnis /app). Der
# Ordner gehört dem Benutzer der Anwendung: Ein neues Docker-Volume, das dort eingehängt wird, übernimmt beim ersten
# Start den Besitzer und ist damit für die Anwendung beschreibbar.
RUN useradd --system --uid 10001 --home-dir /app geschenke && mkdir -p /app/bilder && chown -R geschenke /app
# Bilder (ENT-06): Das Programm vips (libvips) wandelt hochgeladene Bilder nach WebP um. Für HEIC (Fotos vom iPhone)
# braucht es dazu libheif mit dem Decoder libde265. Der kommt als eigenes Paket. Ohne empfohlene Zusatzpakete, damit
# das Image klein bleibt.
RUN apt-get update \
    && apt-get install -y --no-install-recommends libvips-tools libheif-plugin-libde265 \
    && rm -rf /var/lib/apt/lists/*
# vips liest nur Bildformate, deren Leser als sicher für fremde Dateien gelten (JPEG, PNG, WebP, HEIC ...). Leser
# für seltene Formate, die nie für Dateien aus dem Internet gedacht waren, sind damit abgeschaltet. Die Anwendung
# setzt dieselbe Einstellung bei jedem Aufruf von vips selbst; hier gilt sie zusätzlich für die Probe unten.
ENV VIPS_BLOCK_UNTRUSTED=1
# Probe beim Bauen: Lässt sich die HEIC-Beispieldatei aus den Tests nicht umwandeln, entsteht kein Image.
COPY src/test/resources/heic/beispiel.heic /tmp/beispiel.heic
RUN vips copy /tmp/beispiel.heic "/tmp/probe.webp[Q=80,strip]" && rm /tmp/beispiel.heic /tmp/probe.webp
WORKDIR /app
COPY --from=build /app.jar app.jar
USER geschenke
# höchstens 60 % des Speichers, den der Container bekommt, für Java
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60"
EXPOSE 8080
# Gesund ist der Container, sobald die Anwendung auf Port 8080 Verbindungen annimmt; geprüft mit Bordmitteln der Shell,
# ohne zusätzliche Pakete.
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=6 \
    CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080' || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]

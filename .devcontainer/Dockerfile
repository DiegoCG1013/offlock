# Entorno de compilación de Offlock: JDK 21 + Android SDK. Nada se instala en el host.
FROM eclipse-temurin:21-jdk

ARG USER_UID=1000
ARG USER_GID=1000
ARG CMDLINE_TOOLS=commandlinetools-linux-17093898_latest.zip

ENV ANDROID_HOME=/opt/android-sdk
ENV PATH=$PATH:/opt/android-sdk/cmdline-tools/latest/bin:/opt/android-sdk/platform-tools

RUN apt-get update && apt-get install -y --no-install-recommends unzip git curl ca-certificates \
    && rm -rf /var/lib/apt/lists/*

# Usuario "dev" con el mismo UID/GID que el del host, para que los ficheros no acaben siendo de root.
# (La imagen base de Ubuntu trae un usuario "ubuntu" con UID 1000: lo quitamos.)
RUN (userdel -r ubuntu 2>/dev/null || true) \
    && groupadd -o -g $USER_GID dev && useradd -o -m -u $USER_UID -g $USER_GID -s /bin/bash dev

# Android SDK: command-line tools, platform-tools (adb), plataforma 37 y build-tools.
RUN mkdir -p $ANDROID_HOME/cmdline-tools \
    && curl -fsSL https://dl.google.com/android/repository/$CMDLINE_TOOLS -o /tmp/clt.zip \
    && unzip -q /tmp/clt.zip -d /tmp/clt && mv /tmp/clt/cmdline-tools $ANDROID_HOME/cmdline-tools/latest \
    && rm -rf /tmp/clt /tmp/clt.zip \
    && yes | sdkmanager --licenses > /dev/null \
    && sdkmanager "platform-tools" "platforms;android-37.1" "build-tools;36.0.0" > /dev/null \
    && chown -R dev:dev $ANDROID_HOME

USER dev
RUN mkdir -p /home/dev/.gradle /home/dev/.android
WORKDIR /work

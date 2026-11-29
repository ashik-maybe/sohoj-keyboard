FROM docker.io/library/eclipse-temurin:21-jdk-noble

ENV ANDROID_HOME=/opt/android-sdk
ENV ANDROID_SDK_ROOT=/opt/android-sdk
ENV PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
ENV GRADLE_USER_HOME=/root/.gradle

RUN set -eu; \
    apt-get update; \
    apt-get install -y --no-install-recommends \
        ca-certificates \
        curl \
        git \
        python3 \
        unzip; \
    rm -rf /var/lib/apt/lists/*

RUN set -eu; \
    mkdir -p "$ANDROID_HOME/cmdline-tools"; \
    curl -fsSL -o /tmp/commandlinetools-linux.zip \
        https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip; \
    unzip -q /tmp/commandlinetools-linux.zip -d /tmp/cmdline-tools; \
    mv /tmp/cmdline-tools/cmdline-tools "$ANDROID_HOME/cmdline-tools/latest"; \
    rm -rf /tmp/commandlinetools-linux.zip /tmp/cmdline-tools

RUN set -eu; \
    yes | sdkmanager --licenses >/dev/null; \
    sdkmanager --install \
        "platforms;android-36" \
        "build-tools;36.0.0" \
        "platform-tools"

WORKDIR /workspace

CMD ["bash"]

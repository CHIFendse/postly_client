FROM saschpe/android-sdk:37.0-jdk25.0.3_9@sha256:278a830aa583f66d91b5c977e898c796e24d5e11fd18e5ea0aaf1473f2658bf0 AS build

USER root
ENV ANDROID_HOME=${ANDROID_SDK_ROOT}
RUN android sdk install build-tools/36.0.0

WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle/ gradle/
COPY app/build.gradle.kts app/
COPY app/src/main/ app/src/main/

RUN --mount=type=cache,id=postly-android-gradle,target=/root/.gradle,sharing=locked \
    sed -i 's/\r$//' gradlew && sh gradlew --no-daemon :app:assembleDebug

FROM scratch AS apk
COPY --from=build /workspace/app/build/outputs/apk/debug/app-debug.apk /postly-debug.apk

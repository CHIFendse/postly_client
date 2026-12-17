FROM saschpe/android-sdk:37.2-jdk17.0.20_8 AS build

RUN android sdk install build-tools/36.0.0

WORKDIR /workdir
COPY --chown=nonroot:nonroot . .
RUN sed -i 's/\r$//' gradlew && sh gradlew --no-daemon :app:assembleDebug

FROM scratch AS apk
COPY --from=build /workdir/app/build/outputs/apk/debug/app-debug.apk /postly-debug.apk

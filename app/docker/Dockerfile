# JDK 17, build-tools 34, platform 34, Samsung's CUP library and Xiaomi's wearable SDK: the versions build.ps1 uses.
FROM eclipse-temurin:17-jdk

RUN set -e; \
    apt-get update; apt-get install -y --no-install-recommends curl unzip; rm -rf /var/lib/apt/lists/*; \
    get() { curl -fsSL "$1" -o "$2"; echo "$3  $2" | sha256sum -c -; }; \
    cd /tmp; mkdir -p /sdk; \
    get https://dl.google.com/android/repository/build-tools_r34-linux.zip bt.zip \
        e858c4b60069d0431051b225d384413b1643e1289b00a4825aed347f25bd510f; \
    get https://dl.google.com/android/repository/platform-34-ext7_r03.zip pf.zip \
        16fdb74c55e59ae3ef52def135aec713508467bd56d7dabcd8c9be31fa8b20f3; \
    get https://raw.githubusercontent.com/wsvdmeer/Samsung-Gear-Fit-Xamarin-Binding/a5f6e4db6c7f712c251ee1332c5e491e8947fed4/CupSdk/CupSdk/Jars/cup-v1.0.0.jar \
        /sdk/cup.jar 489be5198e5e1a218cd23b98085c2244e3f5dca8e46bf838d830f6320b59ad95; \
    unzip -q bt.zip; mv android-14 /sdk/bt; \
    unzip -qj pf.zip android-34/android.jar -d /sdk; \
    rm bt.zip pf.zip; chmod -R a+rX /sdk

# From Xiaomi's own sample; the sample has no licence, so the library is not in this repository.
RUN set -e; cd /tmp; \
    curl -fsSL https://cdn.cnbj3-fusion.fds.api.mi-img.com/quickapp-vela/interconnect_dev_test_demo.zip -o mi.zip; \
    echo "8e3d74eebda558e2bef45e32f0965c5b77ef939a06cdc55136929f9427a95ca7  mi.zip" | sha256sum -c -; \
    unzip -p mi.zip interconnect_dev_test_demo/libs/xms-wearable-lib_1.4_release.aar > mi.aar; \
    unzip -p mi.aar classes.jar > /sdk/xms-wearable.jar; \
    rm mi.zip mi.aar

ENV ANDROID_JAR=/sdk/android.jar CUP_JAR=/sdk/cup.jar XMS_JAR=/sdk/xms-wearable.jar PATH="/sdk/bt:${PATH}"

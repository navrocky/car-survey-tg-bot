# Stage 1: Build
FROM gradle:9.3.0-jdk21 AS builder

WORKDIR /app

# Copy dependency descriptors first for layer caching
COPY build.gradle.kts settings.gradle.kts ./
COPY gradle/ gradle/

# Pre-warm Kotlin Native toolchain (~600 MB download, cached as a layer)
RUN gradle dependencies --no-daemon || true

# Copy source and build
COPY src/ src/
RUN gradle linkReleaseExecutableLinuxX64 --no-daemon

# Stage 2: Runtime
FROM alpine:3.21

ENV GLIBC_VERSION=2.35-r1

# Install glibc + ldconfig utility (glibc-bin)
# Alpine's libgcc and zlib are NOT used — they are musl-compiled and drag in
# libc.musl alongside glibc, causing a two-libc conflict and segfault at runtime
RUN apk add --no-cache ca-certificates wget \
    && wget -q -O /etc/apk/keys/sgerrand.rsa.pub \
        https://alpine-pkgs.sgerrand.com/sgerrand.rsa.pub \
    && wget -q -O /tmp/glibc.apk \
        https://github.com/sgerrand/alpine-pkg-glibc/releases/download/${GLIBC_VERSION}/glibc-${GLIBC_VERSION}.apk \
    && wget -q -O /tmp/glibc-bin.apk \
        https://github.com/sgerrand/alpine-pkg-glibc/releases/download/${GLIBC_VERSION}/glibc-bin-${GLIBC_VERSION}.apk \
    && apk add --no-cache --force-overwrite /tmp/glibc.apk /tmp/glibc-bin.apk \
    && rm /tmp/glibc.apk /tmp/glibc-bin.apk \
    && apk del wget

# Copy glibc-compiled libz and libgcc_s from the builder.
# These are linked against glibc (Ubuntu/Debian), so they load cleanly alongside glibc.
COPY --from=builder \
    /usr/lib/x86_64-linux-gnu/libz.so.1 \
    /usr/lib/x86_64-linux-gnu/libz.so.1.3 \
    /usr/lib/x86_64-linux-gnu/libgcc_s.so.1 \
    /usr/glibc-compat/lib/

# Rebuild ldconfig cache to include the newly copied libraries,
# then fix the linker symlink (gcompat overwrites /lib/ld-linux-x86-64.so.2)
RUN /usr/glibc-compat/sbin/ldconfig \
    && mkdir -p /lib64 \
    && ln -sf /usr/glibc-compat/lib/ld-linux-x86-64.so.2 /lib64/ld-linux-x86-64.so.2

WORKDIR /app

COPY --from=builder /app/build/bin/linuxX64/releaseExecutable/car-survey-tg-bot.kexe ./bot

ENTRYPOINT ["/app/bot"]

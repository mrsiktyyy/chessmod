# Как собрать jar-файл мода (Chess Mod, Fabric 1.21.11)

Ниже — точная пошаговая инструкция. Всё нужное (JDK 25 и Gradle 9.8.1) уже
скачано в папку `c:\Users\mrsik\Documents\mod\.gradle-dist`, поэтому качать ничего
не нужно.

## Шаг 0. Что требуется

- **JDK 25** — нужен для ЗАПУСКА Gradle (плагин Fabric Loom 1.19.7 собран под Java 25).
  Лежит: `c:\Users\mrsik\Documents\mod\.gradle-dist\jdk25\jdk-25.0.5.1+2`
- **Gradle 9.8+** — Loom 1.19.7 требует ≥ 9.8.0.
  Лежит: `c:\Users\mrsik\Documents\mod\.gradle-dist\gradle-9.8.1\bin\gradle.bat`
- **Интернет** (обычный, где доступен IPv4 к серверам Mojang) — для первой загрузки
  Minecraft 1.21.11, Yarn-маппингов и Fabric API.

> Сам код мода компилируется под **Java 21** (так требует MC 1.21.11), но Gradle
> должен быть запущен на **JDK 25**. Это нормально и задаётся в `build.gradle`
> (`options.release = 21`).

## Шаг 1. Открыть PowerShell в папке проекта

Нажми `Win`, введи `PowerShell`, открой, затем выполни:

```powershell
cd 'C:\Users\mrsik\Documents\mod\chessmod'
```

## Шаг 2. Указать JDK 25 (только в этой сессии PowerShell)

```powershell
$env:JAVA_HOME = 'C:\Users\mrsik\Documents\mod\.gradle-dist\jdk25\jdk-25.0.5.1+2'
$env:Path = "$env:JAVA_HOME\bin;" + $env:Path
java -version
```

`java -version` должен показать `openjdk version "25...`. Если так — всё верно.

## Шаг 3. Собрать мод

```powershell
& 'C:\Users\mrsik\Documents\mod\.gradle-dist\gradle-9.8.1\bin\gradle.bat' build
```

Первый запуск долгий (скачивает Minecraft, библиотеки, маппинги — 200+ МБ).
В конце должно быть:

```
BUILD SUCCESSFUL
```

## Шаг 4. Забрать готовый jar

После `BUILD SUCCESSFUL` файл появится здесь:

```
C:\Users\mrsik\Documents\mod\chessmod\build\libs\chessmod-1.0.0.jar
```

## Шаг 5. Установить мод

1. Скопируй `chessmod-1.0.0.jar` в папку `mods` твоего профиля Fabric **1.21.11**.
2. Нужны установленные **Fabric Loader 0.20.1+** и **Fabric API** (для 1.21.11).
3. Запусти игру, зайди в мир и нажми **P**.

## Быстрый тест без установки (необязательно)

```powershell
& 'C:\Users\mrsik\Documents\mod\.gradle-dist\gradle-9.8.1\bin\gradle.bat' runClient
```

Запустится клиент Minecraft прямо из проекта с уже подключённым модом.

## Если Gradle ругается на Java / версию

- `Unsupported class file major version` / ошибки Loom при старте → Gradle запущен
  не на том JDK. Повтори Шаг 2 и проверь `java -version` = 25.
- `Could not connect to ... mojang / fabricmc` → проблема сети. Нужен доступ по IPv4 к
  `piston-meta.mojang.com`, `piston-data.mojang.com`, `libraries.minecraft.net`,
  `maven.fabricmc.net`. Если у тебя IPv4 закрыт (как в песочнице агента, где работает
  только IPv6) — включи VPN либо добавь в
  `C:\Windows\System32\drivers\etc\hosts` (от админа) IPv6-адреса этих хостов.

## Если совсем не хочешь ставить JDK/Gradle вручную

Всё уже скачано в `.gradle-dist`. Достаточно выполнить два блока команд из
Шагов 2 и 3 — больше ничего устанавливать не нужно.

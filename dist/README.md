# SCE Client — Installer & Distribution

## Building

### 1. Build the game client + version folder
```
gradlew dist
```
This compiles the fat JAR and places it in:
```
dist/versions/SCEClient-1.8.9/
  SCEClient-1.8.9.jar   ← the game JAR
  SCEClient-1.8.9.json  ← version manifest
```

### 2. Build the installer
```
cd installer
gradlew jar
```
Output: `installer/build/libs/SCEClient-Installer.jar`

---

## Distributing to Others

Copy these two files into one folder and send them:
```
📁 SCEClient/
  SCEClient-Installer.jar  ← the installer (built in step 2)
  client.jar               ← rename S.C.E Client-1.2.0-BETA.jar to client.jar
```

Recipient runs the installer with Java 8+:
```
java -jar SCEClient-Installer.jar
```

---

## Manual Installation (without installer)

1. Copy `dist/versions/SCEClient-1.8.9/` into `.minecraft/versions/`
2. Rename `S.C.E Client-1.2.0-BETA.jar` to `SCEClient-1.8.9.jar` and place in the folder
3. Open the Minecraft Launcher → Installations → New → select version `SCEClient-1.8.9`
4. Play!

> ⚠  Minecraft 1.8.9 vanilla must be launched at least once so the launcher
>    downloads the required game assets and libraries.

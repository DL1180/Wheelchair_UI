# Wheelchair UI — Java Swing (Raspberry Pi Vertical Display)

This folder contains the standalone Java Swing desktop version of the redesigned `480×800` vertical Wheelchair Interface (`Main.java`). It requires no external JAR dependencies (standard JDK 17+).

## Run on Raspberry Pi / Linux / macOS
```bash
cd java-swing
javac Main.java
java Main
```

## Run on Windows
```cmd
cd java-swing
javac Main.java
java Main
```

For fullscreen kiosk mode on the Raspberry Pi, uncomment the 3 `setUndecorated` / `setFullScreenWindow` lines inside `createGUI()` in `Main.java`.

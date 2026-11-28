# Wheelchair UI — Java Swing

## Overview

A touchscreen interface developed for an autonomous wheelchair. The application runs locally on a Raspberry Pi 5 and is designed for a 720 × 1280 vertical portrait display, automatically detecting the primary screen resolution and scaling all UI elements proportionally.

The interface uses Java Swing to minimize consumption while the Raspberry Pi handles autonomous navigation and sensor processing.


## Project Location

The application is stored on the Raspberry Pi at:

`/home/pi5/Wheelchair_Ui`

The Java Swing source code is located in the `java-swing` subdirectory.

## Launch Script

The application is compiled and launched using:

`~/launch_wheelchair.sh`

The launch script contains:

```bash
#!/bin/bash
set -e

cd "$HOME/Wheelchair_Ui/java-swing"

javac Main.java

exec java Main
```

Make the script executable:

```bash
chmod +x ~/launch_wheelchair.sh
```

To manually launch the application:

```bash
bash ~/launch_wheelchair.sh
```

The script recompiles the Java source code each time the application is launched.

## Desktop Application

The wheelchair application can be opened directly from Ubuntu's application menu using the **Wheelchair** icon.

The desktop entry is stored at:

`~/.local/share/applications/wheelchair.desktop`

```ini
[Desktop Entry]
Version=1.0
Type=Application
Name=Wheelchair
Comment=Wheelchair Navigation Interface
Exec=/bin/bash /home/pi5/launch_wheelchair.sh
Icon=applications-science
Terminal=false
Categories=Utility;
```

The application can also be pinned to the Ubuntu dock for touchscreen access.

## Updating the Application

After changes have been committed to GitHub:

1. Close the running wheelchair application.
2. Open the Raspberry Pi terminal.
3. Download the latest code:

```bash
cd ~/Wheelchair_Ui
git pull origin main
```

4. Reopen the application using the desktop icon or run:

```bash
bash ~/launch_wheelchair.sh
```

The updated source code will automatically be compiled when the application launches.

## Verifying the Latest Version

To verify that the Raspberry Pi has the latest GitHub commit:

```bash
cd ~/Wheelchair_Ui
git fetch origin
git log -1 --oneline HEAD
git log -1 --oneline origin/main
```

Matching commit IDs indicate that the local and remote branches are at the same version.

## Fullscreen Mode

The application launches automatically in borderless fullscreen kiosk mode (without a title bar or window borders) on the primary touchscreen monitor inside `createGUI()` in `java-swing/Main.java`.

## Offline Operation

An internet connection is required to download updates from GitHub but is not required to compile or launch the standalone application locally.

# Snake Game (Java)

A recreation of the [Google Snake game](https://www.google.com/fbx?fbx=snake_arcade) built with Java Swing. Choose a difficulty, pick a skin, and chase the highest score you can.

This project is a fork of [lab596/Snake-Game-Java-](https://github.com/lab596/Snake-Game-Java-) with improvements to layout, presentation, gameplay, sound, high scores, and installer support.

## Features

- **Three difficulty levels** — Easy, Medium, and Hard (each with different snake speed)
- **Per-difficulty high scores** — saved locally and shown on the game over screen
- **30 snake color skins** — selectable from the Skins menu on the start screen
- **Options menu** — keep window on top, mute sound, delete high scores
- **Sound effects** — eating, turning, and dying (can be muted)
- **Smooth snake animation** — interpolated movement between grid steps

## Screenshots

**Start screen**

![Start screen](images/StartPanel.png)

**Gameplay**

![Gameplay](images/GamePanel.jpg)

**Game over**

![Game over screen](images/EndPanel.jpg)

## Controls

| Key | Action |
| --- | --- |
| Arrow keys | Move the snake |
| Enter | Restart after game over |

From the start screen you can also use the **SKINS** and **OPTIONS** buttons in the top bar.

## Requirements

- **Java 21** or later
- **Maven** — to build from source
- **Windows only (optional)** — `jpackage` and [WiX Toolset](https://wixtoolset.org/) are needed to build the `.msi` installer

## Run the game

### From a pre-built JAR

```bash
java -jar dist/snake-game.jar
```

### Build and run from source

```bash
mvn package
java -jar target/snake-game.jar
```

## Windows installer (optional)

To build the JAR and Windows MSI installer:

```powershell
.\build-msi.ps1
```

Output:

- `dist/snake-game.jar`
- `dist/Snake Game-1.0.2.msi`

## High scores

Best scores are stored separately for Easy, Medium, and Hard. Data is saved to:

```
%USERPROFILE%\.snake-game\scores.dat
```

On most systems that resolves to something like `C:\Users\<YourName>\.snake-game\scores.dat`. The file is encrypted and tied to your user account on that machine.

Use **Options → Delete high scores** in the game to reset all saved scores.

## Project structure

| Path | Description |
| --- | --- |
| `src/main/java/snake/` | Game source code |
| `src/main/resources/sounds/` | Sound effects (`.wav`) |
| `images/` | Screenshots and app icon |
| `dist/` | Built JAR and MSI output |
| `build-msi.ps1` | Build script for JAR + Windows installer |

## Sounds

Sound files live in `src/main/resources/sounds/`:

- `eat.wav` — eating an apple
- `death.wav` — game over
- `turn1.wav` … `turn5.wav` — direction changes

## License

See the upstream repository for license details: [lab596/Snake-Game-Java-](https://github.com/lab596/Snake-Game-Java-).

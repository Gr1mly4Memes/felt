# Felt

A Paper server implementation on Fabric.

> [!WARNING]
> I am a man of moving forward and will **not** support older versions of Felt — only newer versions. If you are running an outdated build, upgrade; there will be no backports or fixes for old releases.

![License](https://img.shields.io/github/license/Gr1mly4Memes/felt?style=flat-square)

## Installing

* Download the jar.  
* Launch with command `java -jar felt.jar nogui`. 
  * The `nogui` argument will disable the server control panel.

## Building

This project builds directly against the editable `upstream/Paper` submodule at the commit pinned in `build-support/paper-sources.json`.

After cloning, initialize and fetch submodules:

```bash
git submodule update --init --recursive
```

If the submodule isn't registered in your clone yet, add it and check out the pinned commit:

```bash
git submodule add https://github.com/PaperMC/Paper.git upstream/Paper
git -C upstream/Paper checkout <commit from build-support/paper-sources.json>
git add upstream/Paper
```

Then build with:

```bash
./gradlew build
./gradlew collect
./gradlew fabricJar
```

### Editing Paper

Open the project from this repository root. The Paper API and server source directories under `upstream/Paper` are Gradle source roots, so they can be edited, indexed, and compiled directly in IntelliJ IDEA.
The files in `patches/` remain the reproducible record of the changes made to the pinned Paper revision:

```bash
# On a fresh, clean upstream/Paper checkout, apply the committed Felt changes once.
./gradlew applyPaperPatches

# After editing upstream/Paper, regenerate the per-file patches.
./gradlew rebuildPaperPatches

# Confirm the editable checkout and patch files describe the same code.
./gradlew checkPaperPatches
```

Do not commit changes inside the Paper submodule. Commit the regenerated files under `patches/` and the updated submodule pointer only when intentionally upgrading Paper.

## Credits

Felt was originally forked from [Arclight](https://github.com/IzzelAliz/Arclight) by IzzelAliz. Huge thanks to the Arclight project and its contributors — Felt has since diverged significantly and is being developed as its own project.

## License

This project is licensed under [GPL v3](LICENSE).

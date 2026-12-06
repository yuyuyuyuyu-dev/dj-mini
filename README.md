# DJ Mini

A music player for Android that Gemini can use to play the music files saved on your device.

[![CI](https://github.com/yuyuyuyuyu-dev/dj-mini/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyuyuyuyu-dev/dj-mini/actions/workflows/ci.yml)
[![Publish](https://github.com/yuyuyuyuyu-dev/dj-mini/actions/workflows/publish.yml/badge.svg)](https://github.com/yuyuyuyuyu-dev/dj-mini/actions/workflows/publish.yml)
[![Release](https://img.shields.io/github/v/release/yuyuyuyuyu-dev/dj-mini)](https://github.com/yuyuyuyuyu-dev/dj-mini/releases)
[![License](https://img.shields.io/github/license/yuyuyuyuyu-dev/dj-mini)](LICENSE)
[![Last commit](https://img.shields.io/github/last-commit/yuyuyuyuyu-dev/dj-mini)](https://github.com/yuyuyuyuyu-dev/dj-mini/commits/main)
[![Android](https://img.shields.io/badge/dynamic/regex?url=https%3A%2F%2Fraw.githubusercontent.com%2Fyuyuyuyuyu-dev%2Fdj-mini%2Fmain%2Fapp%2Fbuild.gradle.kts&search=minSdk%20%3D%20(%5Cd%2B)&replace=API%20%241%2B&label=Android&logo=android)](https://developer.android.com/about/versions)
[![Kotlin](https://img.shields.io/badge/dynamic/toml?url=https%3A%2F%2Fraw.githubusercontent.com%2Fyuyuyuyuyu-dev%2Fdj-mini%2Fmain%2Fgradle%2Flibs.versions.toml&query=%24.versions.kotlin&label=Kotlin&logo=kotlin)](https://kotlinlang.org)
[![Renovate](https://img.shields.io/badge/renovate-enabled-brightgreen?logo=renovate)](https://renovatebot.com)
[![ktlint](https://img.shields.io/badge/code%20style-ktlint-FF4081)](https://pinterest.github.io/ktlint/)
[![Biome](https://img.shields.io/badge/Checked_with-Biome-60a5fa?logo=biome)](https://biomejs.dev)

## Table of contents

- [Why](#why)
- [What it does](#what-it-does)
- [How to use it](#how-to-use-it)
- [License](#license)

## Why

To make a smart speaker that plays the songs you really want to hear, even ones no streaming service has.

Smart speakers play only songs from music streaming services. On a busy morning there is no time to pick up a phone and start music by hand either. So while you get ready in the morning, you cannot hear a song that no streaming service has, however much you want to.

On Android, Gemini answers "OK Google", so it could be the voice of such a speaker if a music player let Gemini use it. With that player, an Android tablet set aside for it, and a speaker connected to the tablet, you could build a smart speaker that plays your own music files.

DJ Mini is that music player.

## What it does

Ask Gemini, and DJ Mini plays the music files saved on the device:

| Ask for                                | DJ Mini plays                                                                                                                                                  |
| -------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| A song, by its title, artist, or album | That song, and then songs that sound like it. Each next song is picked at random from the three that sound most like the song before, and no song plays twice. |
| An album                               | Every song of the album in track order, and then it stops.                                                                                                     |
| An artist                              | Every song by the artist once, and then it stops. Each next song is picked from the three songs by the artist that sound most like the song before.            |
| A songwriter                           | Every song whose music or lyrics the person wrote, once each, and then it stops. Songs that the person only performs are not played.                           |

Gemini uses DJ Mini through [AppFunctions](https://developer.android.com/ai/appfunctions). When the device does not support them, DJ Mini says on its screen that Gemini cannot use it.

## How to use it

TODO: DJ Mini is not on Google Play yet. Write how to get and use it once it is.

## License

[MIT License](LICENSE)

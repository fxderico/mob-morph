# mob morph

a fabric mod that lets you become any mob in minecraft. not "wear a mob skin". actually become it. the hitbox, the health, the speed, the weaknesses, the attacks, the whole personality. identity crisis included at no extra cost.

## see it in action

this is the headless test from below, recorded straight off a virtual screen on 26.4. nobody is playing. the robot right clicks a cow 5 times, becomes a cow, taps sneak 10 times, turns back, becomes an enderman and steals a dirt block, becomes a skeleton and fires the bow that never breaks, becomes a zombie that other zombies ignore, then becomes the wither and starts firing skulls. 39 seconds of pure character development.

<video src="https://github.com/fxderico/mob-morph/raw/main/media/headless-test.mp4" controls autoplay loop muted playsinline width="100%"></video>

![mob morph headless test](media/headless-test.gif)

## download

grab the jars from the [releases page](https://github.com/fxderico/mob-morph/releases/latest). pick the one with your minecraft version in the name, drop it in your `mods` folder, done. fabric api comes built in, so that's literally it. if you pick the wrong one the game will tell you, loudly.

## versions

| minecraft | status |
| --- | --- |
| 1.21.11 | done, tested |
| 26.1 | done, tested |
| 26.2 | done, tested |
| 26.3 | done, tested |
| 26.4 | done, tested |

each version is its own folder with its own jar. grab the one that matches your game. mojang renamed half the codebase between 26.1 and 26.4 so no, one jar can't do all of them. we tried being lazy. it didn't work.

needs fabric loader. that's it. fabric api is bundled inside the jar (only the bits the mod uses, so it stays under 1 mb). already have fabric api installed? cool, keep it. the loader sees both copies, keeps the newest one and quietly ignores the other. no crash, no "duplicate mod" screen, no drama.

works in singleplayer and on servers (install it on the server and on every client). realms can't run mods, so no, you can't be a creeper on realms. take it up with mojang.

## how to morph

right click a mob **5 times within 5 seconds**. congrats, you are now that mob. your mom would be so proud.

mobs that open a menu or let you ride them (villagers, horses, camels, saddled pigs, striders, happy ghasts, etc.) need **sneak + right click** instead, so you don't accidentally become a llama while trying to trade. it happens to the best of us.

## how to stop

tap **sneak 10 times within 12 seconds**. holding it down doesn't count, you gotta actually tap it. yes, you will look like you're twerking at the mob. that's the price of humanity.

(if you use toggle sneak, every other press counts, so it's 20 presses. or just switch to hold.)

ops can also use `/morph <mob> [players]` and `/unmorph [players]`. everyone can use `/morphhelp` to see their controls.

## controls while morphed

- **left click** = the mob's main move
- **right click** = the mob's other move
- both only work with an empty main hand, so you can still mine, eat, open doors and live your life

## bosses

the wither, the ender dragon, the warden and the elder guardian are **op only**. we are not giving every random on the server a portable apocalypse.

## some highlights

**enderman**: left click a block to pick it up, left click again to put it down. right click to teleport (sneak to teleport where you're looking). arrows can't hit you, you just blink away. if a player looks you in the eyes you get the creepy face, strength and speed, and they glow for you. water hurts. like, emotionally too.

**wither**: morphing in plays the full spawn sequence: 11 seconds of charging, then a big boom. you get your own wither boss bar. right click shoots wither skulls, sneak + right click shoots the blue skulls that eat blocks. you regenerate, and below half health arrows bounce off. great for parties.

**warden**: you sense vibrations (anything moving near you glows), right click is a sonic boom that goes through walls, left click roars, and nearby players get darkness. you are the vibe check.

**creeper**: right click lights your fuse, right click again to chicken out. if you don't, you explode and die, because that's what creepers do. lightning makes you charged. we warned you.

**skeleton** (and stray, bogged, parched): you spawn with your bow. it never breaks and never runs out of arrows, no enchantments needed, it just works like a skeleton's bow. strays shoot slowness, boggeds shoot poison. you also burn in the sun, so maybe wear a helmet. it's called fashion.

**bee**: fly around, collect nectar from flowers, grow crops, fill hives. your first sting poisons. then you die soon after. nature is metal.

**chicken**: you fall slowly and lay eggs. that's the whole job. honestly kind of relaxing.

**bat**: you fly. you are also a bat. that's it. that's the bat.

**cow**: other players can milk you with a bucket. we're not going to make a joke here. we're better than that.

## every mob has its own gear

mobs come with the stuff they normally carry:

- skeletons, strays, boggeds, parcheds, illusioners: bow
- pillagers: crossbow
- vindicators: iron axe
- wither skeletons: stone sword
- piglins: golden sword and crossbow
- piglin brutes: golden axe
- zombified piglins: golden sword
- vexes: iron sword
- drowned: trident
- snow golems: endless snowballs

plus whatever that exact mob was actually holding when you morphed into it. mob gear never breaks, bows and crossbows never need arrows, and none of it is enchanted to cheat. it can't be dropped, it isn't kept on death, and if you stash it in a chest it crumbles the second someone who isn't that mob picks it up. no infinite bow smuggling. we see you.

## mobs react to you

- monsters leave you alone if you look like a monster (unless you hit them first, then it's personal)
- iron golems and snow golems hunt monster players
- wolves hunt skeleton players, sheep players and rabbit players
- creepers run away from cat players
- villagers panic at zombie and illager players

finally, a social life.

## other stuff that just happens

- your hitbox, health, armor, speed, jump and step height match the mob
- flying mobs fly, swimming mobs swim, spiders climb walls and ignore cobwebs
- undead burn in the sun, endermen and blazes hate water, fish and dolphins dry out on land
- slimes and magma cubes can only hop, and split into smaller ones when they die
- zombies drown into drowned, husks drown into zombies, skeletons freeze into strays
- piglins and hoglins zombify outside the nether
- zombies turn villagers they kill into zombie villagers, and zombie villagers can be cured (weakness, then a golden apple)
- lightning turns pigs into zombified piglins, villagers into witches, and swaps mooshroom colors
- other players can ride morphed horses, pigs, camels, striders, llamas and happy ghasts (sneak to get off)
- you sound like the mob. hurt sounds, death sounds, footsteps, ambient noises, all of it

## releasing

put the new version in the `RELEASE` file (like `1.0.1`) and push to main, or push a tag like `v1.0.1`. github actions builds all five jars and makes the release for you. robots doing the boring part, as god intended.

## building it yourself

needs jdk 25. the 1.21.11 jar targets java 21, the 26.x jars need java 25 (so does the game).

```
cd 26.4        # or 1.21.11, 26.1, 26.2, 26.3
./gradlew build
```

the jar ends up in `<version>/build/libs/`.

there's also a headless client test (the one in the video up top) that boots the real game, right clicks a cow 5 times, taps sneak 10 times, picks up a block as an enderman, shoots a skeleton bow, gets ignored by a zombie and spawns a wither:

```
xvfb-run -a ./gradlew runClientGameTest
```

on 26.3 and 26.4 the new renderer wants an srgb window that xvfb's glx can't give it, so tell sdl to use egl instead:

```
SDL_VIDEO_FORCE_EGL=1 xvfb-run -a ./gradlew runClientGameTest
```

it passes on all five versions. we checked. more than twice, because the wither kept being dramatic.

## faq

**can i morph into a player?** no. you already are one. go outside.

**can i morph into an armor stand?** no. it's not alive, no matter how much it judges you.

**why did i turn back into a human?** you tapped sneak 10 times in 12 seconds. stop twerking if you want to stay a goat.

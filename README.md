# AutoMine (Fabric, Minecraft 1.21.11, client-side)

## Setup
1. Go to https://fabricmc.net/develop and generate a 1.21.11 template (Yarn mappings, Fabric API on, mod id `automine`).
2. Copy the `src/` folder from this zip into the template (replace its `src/main/resources/fabric.mod.json`, delete the template's example classes/mixins and any mixin entries in fabric.mod.json).
3. `./gradlew build` -> jar in `build/libs/`.

## Keys (rebind in Controls > AutoMine)
- Z: set corner 1 to the block you are looking at
- X: set corner 2
- V: start / stop the miner
- C: clear selection
- M: cycle mode: Auto / 1x1 / 3x3

## How it works
- White outline around the whole area + a white outline on every block still left to mine.
- 1x1 (normal pickaxe): aims at each block, one at a time, nearest first.
- 3x3 (drill): the area is cut into 3x3 tiles in the plane you are facing; it aims at the CENTER block of each tile so the drill always breaks a clean 3x3. Edge tiles overlap inward so no gaps. Leftovers get mined 1x1.
- Auto mode treats any held item with "drill" or "hammer" in its id/name as a 3x3 tool. Use M to force 1x1 or 3x3.
- It only mines what is in reach and not blocked, so walk along as it clears (it tells you when to move closer).
- If a dimension of your area is under 3 wide, a 3x3 drill will break a bit outside it.

Only use this where automation is allowed (singleplayer / your own server). Most public servers ban it.

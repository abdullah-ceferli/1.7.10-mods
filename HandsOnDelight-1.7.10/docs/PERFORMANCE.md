# Kitchen UI measurements

Native Minecraft 1.7.10 / Forge 1614 / Java 8 desktop, with Farmer's Delight Classic, Croptopia and NEI. Each case draws the real open station screen 60 times after 12 warmups in a disposable world. Results measure GUI draw work, not full-game FPS. Phone/Zalith results remain untested.

| Case | Before median ms | After median ms | Before bytes/draw | After bytes/draw |
| --- | ---: | ---: | ---: | ---: |
| board-empty | 1.1248 | 0.8052 | 77,810 | 10,252 |
| board-stocked | 67.0605 | 0.9464 | 264,956,310 | 11,553 |
| pot-empty | 0.8180 | 0.8110 | 77,120 | 11,693 |
| skillet-empty | 0.7324 | 0.6698 | 73,392 | 9,496 |
| stove-empty | 0.7883 | 0.6646 | 73,301 | 9,264 |

The main defect rebuilt the full recipe catalog for every usable inventory item every frame. A stocked board allocated about 265 MB per draw. The drawer now caches eligibility by item, damage and NBT. Recipe availability uses one snapshot and cached results. Rendering submits the unchanged book geometry in seven batches instead of 84 and groups faded icons by page, preserving explicit texture-state cleanup.

All installed board recipes are shown without food when the right-page craftable-only switch is off. The original switch tooltip and empty-filter animation are retained. An unavailable empty Recent tab falls back to All.

The baseline and optimized JSON files include fixture hashes, copied-mod hashes and test directories. The optimized fixture also verifies cache invalidation, carried/station ingredients, no inventory consumption and exact old/new book pixels at three animation angles.

# FunnelArmor

Paper 26.3 / Java 25 / Gradle

A prototype Minecraft plugin for four floating sci-fi funnel drones around a player, controlled by a custom leather horse armor item.

## Current prototype (v0.3.2)
- Four selectable ItemDisplay drone types. Each separately obtained controller displays one orbiting drone.
- Right-click fires a cyan particle beam towards the view target, with 2 HP damage.
- Custom Blockbench .bbmodel drones, custom item resource pack, and a /funnel pack command.
- The client needs to accept the resource pack; remote clients need a reachable pack distribution URL.
- This is a prototype; build/runtime verification and deployment configuration are ongoing.

## Development
Open the complete IntelliJ Gradle project (v0.3.0) and use JDK 25. The project files should be committed here separately.

## Historical experiment (reference only)
Before FunnelArmor, a separate IronGolemModelStarter experiment used BetterModel 3.x to apply ferroseed/ferrothorn Blockbench models to only command-spawned iron golems. Tests showed that the model could load, but its initial pose was incorrect until the idle animation `iddleferrothorn` was played. There was also an experiment to replace a witch model using a YSM model, but conversion from the encrypted .ysm format was not completed.

This historical BetterModel work **is not part of FunnelArmor's active source or dependency set**, and should only be revisited if we later want custom-modeled mobs.

## Repository status
The v0.3.1 Java source, all five Blockbench model source files, resource-pack JSON/texture sources and the bundled `src/main/resources/funnel-pack.zip` have been committed. The Gradle Wrapper JAR and launch scripts are not currently committed, so use an installed Gradle 9.1+ via IntelliJ until a valid wrapper is added. Gradle and in-game runtime have not been tested here.

## Individual variants and pack fix (v0.3.2)
- `/funnel give 1`, `/funnel give 2`, `/funnel give 3`, `/funnel give 4` supply one distinct funnel controller each; `/funnel give all` supplies all four.
- Holding one controller displays only its associated floating drone; beam damage remains 2 HP.
- The controller model remains hidden in hand. Each drone uses a unique PDC variant value.
- Fixed missing textures caused by 3D block models referencing item-atlas textures. The resource pack now places its PNG at `assets/funnel/textures/block/funnel.png` with a `funnel:block/funnel` reference.
- The updated resource pack is bundled into `src/main/resources/funnel-pack.zip`. Clients must accept the new pack and reload resources (F3+T). For troubleshooting, inspect `.minecraft/logs/latest.log` after loading.

## Four distinct drone designs (v0.4.0)

The four separately obtainable `.bbmodel` source models were redesigned with different silhouettes:

| Item | Look | Cubes |
| --- | --- | ---: |
| `/funnel give 1` | Tall articulated white-and-navy fin with long parallel panels and a forward emitter | 31 |
| `/funnel give 2` | Compact heavy red armored pod with central cannon and rear thruster | 24 |
| `/funnel give 3` | Wide pearl-white winged petal/butterfly unit with swept wing tips | 22 |
| `/funnel give 4` | Dark-blue X-shaped interceptor with cyan wing edges and long gun | 22 |

All four have unique in-inventory custom models. The hand transforms remain hidden, and the floating ItemDisplay uses the `fixed` transform. These are **original science-fiction designs informed by recognizable funnel silhouettes, not exact copies**.

Gradle produces the embedded resource pack from `resourcepack/` during each build. Use the JAR from a successful Actions run. Reconnect to the server and accept the updated pack (or install the newly generated pack manually). Real in-game rendering still requires visual verification.

## v0.5.0: multi-drone formations
Each item remains separate. `/funnel give 1` deploys **6** tall fin funnels, `/funnel give 2` deploys **6** heavy red funnels, `/funnel give 3` deploys **12** white petal bits (two rings of 6), and `/funnel give 4` deploys **3** white shield funnels with red glowing frames. These are homage-like original designs, not exact copies. The display scale defaults to **1.45** in `drones.model-scale`, with orbit radius **1.65**; adjust the config on an existing server manually. All visible drones emit particle beams on right-click, but a successful hit still deals **2 HP total** (not 2 HP per drone).\n
## v0.6.0: five selectable formations

All four funnel types support these independent, per-item layouts:

| Mode | Japanese | Behavior |
| --- | --- | --- |
| `orbit` | 周回 | Circle the player; 12 bits use two staggered rings |
| `wings` | 左右展開 | Escort the player's left and right flanks |
| `rear` | 背面待機 | Fan formation behind the player |
| `front` | 前方防御 | Arc in front, especially suitable for three shield drones |
| `spiral` | 螺旋 | Rotating three-dimensional helix |

Hold the controller, then **sneak + right-click** to cycle styles (normal right-click still shoots). Use `/funnel formation <orbit|wings|rear|front|spiral|next>` for a named style, and `/funnel formation` to display current selection. The mode is stored in item metadata and survives reconnects. The action bar and item lore reflect the selection. Only the server plugin needs updating; the models and resource pack did not change.

JUnit tests cover formation geometry and all drone counts.

## v0.7.0: Unicorn shield guard (offhand only)

Place the **variant 4 Unicorn-style shield funnel controller** in the offhand and right-click to toggle a forward-facing three-shield defensive barrier. Only variant 4 has this function.

- Toggle with offhand right-click; `/funnel shield` is an alternative if the client uses the main-hand item instead of issuing an offhand interaction.
- Three shield ItemDisplays form a front wall about 1.85 blocks ahead of the player, following the player's yaw and position.
- Intercepts inbound Bukkit Projectile entities whose travel path crosses the front shield field (about 3.4 blocks wide and 0.2–2.65 blocks above the feet). Cancels incoming projectile-hit damage as a fallback.
- Uses a one-tick projectile check and removes intercepted projectiles with particles/sound. It does not consume the shield controller, damage friendly/self-fired projectiles, or protect against melee attacks and area/explosion damage.
- Automatically deactivates on changing world, death, leaving, or removing the shield controller from the offhand. The other three funnel variants cannot activate the shield.
- The normal five deployment patterns and main-hand funnel shooting remain available, but variant 4's normal orbiting displays are suppressed when its offhand guard is active for the same player.

The shield uses the **existing** variant 4 model: only the JAR needs updating. Verify in-game with arrows/tridents and check for conflicts with other projectile-control plugins.

## v0.7.1 — Unicorn shield model v5

The fourth (Unicorn-style) funnel has been replaced by the user's edited
`models/funnel_drone_4.bbmodel` (137 cubes). The model uses a dedicated
256x256 texture (`assets/funnel/textures/item/funnel_drone_4.png`) and
grouped UV regions for editable coloring.

The corresponding game model `assets/funnel/models/item/funnel_drone_4.json`
is exported from the Blockbench model, with coordinates and rotations preserved
and UV coordinates converted from pixels (0–256) to Minecraft's 0–16 units.
The resource-pack build includes it automatically, including both item and
block atlases.

Existing v0.6.0 formations and v0.7.0 offhand shield interception are unchanged.
Replacing the JAR updates the embedded resource pack; no separate GitHub
resource-pack upload is required.

## v0.7.2 — Shield facing and animated actions

- **Offhand Unicorn guard** now faces the opposite way from v0.7.1, fixing the reversed front/back face. Set `shield.facing-yaw-offset: 180` to switch it back for custom models.
- Right-click with the Unicorn controller in the offhand: the three shields glide from near the shoulders into a front defense wall over `shield.deploy-ticks: 12` (ease-in/out), turning to face front as they move.
- Right-click again: the shields return to the shoulders and disappear over `shield.retract-ticks: 12`. If you switch modes mid-animation they smoothly reverse.
- Projectile protection activates after the wall finishes deploying, and is immediately disabled when retraction starts. Defense is not active during the initial deployment, making the visual and gameplay states consistent.
- Normal **main-hand right-click shooting** now gives deployed drones a brief forward firing-pulse motion (8 ticks, up to `drones.shot-recoil-blocks`). The beam damage and cooldown are unchanged.
- The five formations, all model files and the embedded pack remain otherwise unchanged.

## v0.7.3 — Aim the muzzle and arrange a 3-petal shield

Uses the existing v5 Unicorn model and `ItemDisplay` rotations. No BetterModel,
external animation plugin, changed bbmodel or resource-pack update is required.

- **Main-hand right-click (variant 4 only)**: while firing, each visible
  shield rotates its full model so the two lower gun muzzles (model -Y) aim
  at the exact ray-trace target (entity/block or range end). The rotation
  ramps up and returns to idle over 8 ticks, alongside the existing recoil.
  Other funnel models are unaffected; damage/cooldown remain unchanged.
- **Offhand shield defense**: three ItemDisplays glide together into a
  **three-petal rosette**. The bottom shield and the upper-left / upper-right
  shields overlap at the center. The upper shields roll -120/+120 degrees
  around the model face (local Z); their Z depths are slightly staggered to
  prevent texture flicker. The protective hit-plane and 12-tick transitions
  are unchanged.
- Pure geometry/JUnit tests cover the completed flower arrangement,
  progressive animation, and barrel-aim rotations toward targets at
  multiple player yaw angles.
- A whole-model rotation is used for aiming: moving the twin barrels alone
  would require separating the model into individually controlled displays.

## v0.7.4 — Instant Unicorn muzzle snap and vertical spiral tower

- **Unicorn main-hand firing:** twin barrels now turn to the ray-trace target
  **immediately on right-click**, instead of easing into the aim over several
  ticks. Aim is held through tick 3, and eases back during ticks 4–8. The return
  completion time remains 8 ticks; existing 8-tick firing recoil is unchanged.
  An immediate `ItemDisplay` update with zero interpolation ensures the initial
  snap does not wait for the normal drone update loop.
- **Spiral formation:** redesigned from a mostly flat orbit to a visibly
  **vertical double-helix tower**. Drones form two opposite rotating strands,
  with 3.6 blocks of height separation. Variant 4 has 2 tiers, variants 1/2
  have 3 tiers, and variant 3 has 6 tiers. The `spiral` selection remains
  available in the same formation cycle.
- Other formations, offhand three-petal shield defense, model textures, and
  damage/cooldown values are unchanged.

## v0.7.5 — Cloudflare R2 automatic resource-pack publishing

GitHub Actions creates the JAR and the **exact same** resource-pack ZIP from
`resourcepack/`. After a successful build on `main`, it can upload the ZIP
to your Cloudflare R2 bucket without opening a port on the Paper/Velocity PCs.

### Cloudflare one-time setup

1. In Cloudflare R2, create a bucket (e.g. `funnelarmor-packs`).
2. Under bucket **Settings**, enable public access using a **Custom Domain**
   (recommended for regular usage). You can use the automatically assigned
   **r2.dev Public Development URL** for testing only; it is rate-limited.
3. Under **R2 > Manage API Tokens**, create an S3-compatible API token
   restricted to that bucket with **Object Read & Write** permission.
   Copy its Access Key ID and Secret Access Key; never paste them into Git
   or your Paper `config.yml`.
4. In this GitHub repository, go to **Settings > Secrets and variables > Actions**.
   Add **Repository variables** `R2_ACCOUNT_ID` (Cloudflare account ID),
   `R2_BUCKET` (bucket name), and optionally `R2_PUBLIC_BASE_URL`
   (the public HTTPS URL, **not** the S3 API endpoint).
   Add **Repository secrets** `R2_ACCESS_KEY_ID` and
   `R2_SECRET_ACCESS_KEY`.
5. Run the GitHub Actions workflow on `main` (or make any commit).
   The `publish-r2` job runs **only when** the R2 account ID and bucket
   variables are present and the build succeeded. The job will stop with
   a clear error if its credentials are missing.
6. On your Paper PC, update `plugins/FunnelArmor/config.yml`:

   ```yaml
   pack:
     send-on-join: false
     require: false
     external-base-url: "https://packs.example.com"  # YOUR public R2 domain
     external-url: ""
     embedded-http:
       enabled: false
   ```

   Edit these keys in your existing config; keep the remaining settings
   unchanged. Use your actual public R2 base URL, without a ZIP filename.
   Replace the Paper JAR with the **matching JAR from the same Actions run**
   that successfully published to R2, then restart Paper.

### Behavior and diagnostics

- The uploaded filename is `funnel-pack-<ZIP-SHA1>.zip`; the plugin
  computes that exact name from the SHA-1 of its embedded ZIP.
  Example result: `https://packs.example.com/funnel-pack-<SHA1>.zip`.
  Each release has an immutable URL, preventing stale CDN files and mismatched
  JAR/packs. Do not delete older pack objects while old JARs are in use.
- Test from an external client: `/funnel status` shows the URL, hash and
  size. `/funnel pack` requests the pack again. Check Paper console for
  `SUCCESSFULLY_LOADED` or `FAILED_DOWNLOAD`.
- If `publish-r2` says **skipped**, set the GitHub Actions repository
  variables. If it fails on upload, check the R2 S3 API credentials and
  bucket-scoped permissions. If the upload succeeds but loading fails, check
  that the **public** domain is enabled and the Paper config uses it.
- Do not put your private S3 API endpoint
  (`https://<ACCOUNT_ID>.r2.cloudflarestorage.com`) in `external-base-url`.
  That endpoint requires authentication and will not serve a public pack.
- `pack.external-url` remains an exact URL override. When either external
  URL or external base URL is present, the embedded HTTP listener is disabled,
  so **no new port forwarding** is needed.
- Publishing is intentionally skipped for pull requests and remains inactive
  until your own Cloudflare account is configured.

## v0.7.6 — Spiral model facing fix

The tall double-helix path and 3.6-block height stay the same. Correct
the model-facing yaw from `angle + 90°` to `angle - 90°`: the previous
tangent formula accidentally pointed the funnels **inward** toward the
helix center, showing their backs/edges. They now face **outward**.

This does not change the direction of travel / helix winding, the other
four formation modes, the main-hand aiming animation, or the offhand
three-petal defense. No resource-pack or Blockbench edits are needed.
A geometry test verifies the outward orientation at several ticks
across all four models.

## v0.7.7 — GitHub Releases distribution, replacing R2

**No credit card, Cloudflare account, R2 API token or Paper port forwarding
is required** for this distribution method.

GitHub Actions builds the Java JAR, tests and bundled ZIP together. For each
successful `main` build **in a public repository**, the `publish-release`
job uses the built-in `GITHUB_TOKEN` (`contents: write`) to publish the
identical ZIP as a GitHub Release asset:

```text
https://github.com/a-server-dev/FunnelArmor/releases/download/pack-<SHA1>/funnel-pack-<SHA1>.zip
```

The `<SHA1>` portion is the lowercase 40-character SHA-1 checksum of the
**bundled ZIP**, not the JAR. Every URL is immutable and old pack releases can
be reused without overwrites. The workflow confirms anonymous public ZIP
download and verifies its SHA-1 against the generated ZIP.

The plugin offers this link automatically on join, without changing model,
combat, beam, or formation behavior. Set `pack.github-releases.enabled: true`
and `pack.github-releases.repository: "a-server-dev/FunnelArmor"` (defaults
also apply to older config files). The existing `pack.external-url` and
`pack.external-base-url` may override it. Its embedded HTTP listener is
disabled when GitHub Releases is active. `/funnel pack` sends it again.

### Important: current repository privacy

**a-server-dev/FunnelArmor is currently PRIVATE.** GitHub Release assets
inside private repositories are **not anonymously accessible** to Minecraft
clients. Accordingly, `publish-release` is deliberately skipped while
this repository is private. Its JAR and ZIP build artifacts remain available
to authorized repository users, but are **NOT playable public pack URLs**.
The GitHub workflow does not alter visibility. To activate public delivery:

1. **Either** intentionally change this repository to PUBLIC **after auditing
   all files and historical commits for sensitive information**; then
   re-run the `Build and publish resource pack` workflow on `main`.
2. **Or**, to keep the source private, use a separate PUBLIC GitHub repository
   dedicated to pack releases, and configure an authorized cross-repository
   write token / GitHub App credential for its release publishing. That
   cannot be done with this source repository's `GITHUB_TOKEN` alone.

Once a public release has been successfully uploaded and externally verified,
install **the matching JAR from the same successful workflow** and restart
Paper. For existing server configs, leave any previous R2 override URL
fields blank. `/funnel status` shows the actual SHA-1 and URL.

GitHub Release asset downloads use HTTPS redirects. Although the workflow
checks that a public unauthenticated client can download the ZIP and verify
its SHA-1, actual Minecraft client compatibility should still be verified.

## v0.7.8 — Public GitHub Releases and quiet runtime messages

- Once the repository is public, a successful GitHub Actions build on main automatically uploads the exact resource-pack ZIP to a publicly accessible GitHub Release.
- Commented out repeated in-game formation-switch and shield deploy/return action-bar and chat notices.
- The player can still explicitly query a mode with /funnel formation. Errors remain visible.
- Routine pack-offer, success and server-log messages are commented out. Download failures remain visible and direct users to /funnel status.
- No changes to models, gameplay, flight paths or resource-pack bytes.

## v0.7.9 — Direct GitHub raw resource-pack delivery

The GitHub Releases ZIP was confirmed available and checksum-valid from GitHub Actions,
but some Minecraft clients can fail while following its short-lived signed CDN redirects.
The exact client failure reason requires inspection of the player's latest.log.

To remove that potential failure point, a separate publish-direct Actions job now
commits the identical ZIP to the public pack-assets branch at an immutable filename
funnel-pack-<ZIP_SHA1>.zip. The job checks HTTP 200, ZERO redirects and downloaded
SHA-1 byte equality. It uses only GITHUB_TOKEN and does not need a credit card or
port forwarding. The GitHub Releases workflow continues as a fallback/archive.

By default (including preexisting config.yml), the plugin downloads from:
https://raw.githubusercontent.com/a-server-dev/FunnelArmor/pack-assets/funnel-pack-<SHA1>.zip

Set pack.github-raw.enabled: false to return to the GitHub Releases URL.
Explicit pack.external-url and pack.external-base-url overrides take precedence.
The server must use the matching JAR after publish-direct succeeds. If the client
still reports FAILED_DOWNLOAD, open .minecraft/logs/latest.log for the HTTP or TLS
exception; the server can only see the status, not the client's exact error.

## v0.7.10 — Manual-only pack delivery and command tab completion

- Login never automatically calls the Minecraft resource-pack prompt.
- Players only receive the resource pack when `/funnel pack` is executed
  explicitly; admins may send it to an online user with `/funnel pack <player>`.
  Manual requests add only the FunnelArmor pack and preserve ResourcePackFlow packs.
  FunnelArmor ignores status events for other pack IDs.
- `pack.send-on-join` is set to `false` in the bundled config and
  is no longer used by the code, even if an existing config still says true.
- `/funnel <TAB>`: displays usable subcommands with permission filtering.
- `/funnel formation <TAB>`: orbit, wings, rear, front, spiral, next.
- `/funnel give <TAB>`: 1, 2, 3, 4, all (admin only); a third argument
  suggests online player names.
- `/funnel pack <TAB>`: online players (admin only), otherwise no target.
- Existing commands, combat behavior, resource pack bytes, models, and
  published GitHub ZIP URLs are unchanged.

## v0.7.13 — Uniform fin orientation + glass BlockDisplay barrier

- Correct all variant-1 (ν fin funnel) ItemDisplay yaw by +90 degrees, including stored, orbit, wings, rear, front, spiral. Variants 2/3/4 are unchanged.
- All six variant-1 offhand barrier displays now share the same model yaw (no alternating 180-degree pairs).
- New `fin-funnel.model-yaw-offset: 90` configuration, read dynamically, defaults to 90 for existing installations.
- During active offhand barrier mode spawn **five** thin WHITE_STAINED_GLASS BlockDisplays: front, back, left, right, and overhead. These are visual-only entities, not real blocks and do not alter world terrain, player movement, or other block entities. No floor to avoid obstructing movement.
- The glass bounds match `FinBarrierGeometry`: horizontal +/-1.48 blocks, vertical 0.28–3.14 blocks relative to player feet. The glass follows the player's rotation and position, and cleans up on retract, death, quit, dimension change, or plugin disable; orphan cleanup includes BlockDisplay.
- Configure `fin-barrier.glass-enabled` and `fin-barrier.glass-thickness` (default 0.035, visual thickness).
- Existing projectile and hitscan beam interception and 0.5 HP beam damage remain unchanged. Resource pack bytes are unchanged.

## v0.7.14 — fin-funnel orientation and immediate muzzle aim

- Model's two different reference axes are now handled independently: the
  unfolded U-shaped model fires toward local -X; the folded rod runs along local
  +Y. Previously, a single +90-degree yaw adjustment was applied to both.
- Fin funnel stored and stationary formations use forward-facing yaw. ORBIT and
  SPIRAL face radially outward; barrier corners face inward, and the remaining
  two folded units stay behind the player.
- Folded rods lie horizontally thanks to a model-local Z rotation, configurable
  using fin-funnel.folded-roll-degrees (default 90 degrees).
- Six shooting fin funnels snap their -X muzzles to the actual ray trace hit,
  hold for 3 ticks, then ease back to the formation heading by tick 8 (the same
  timing as the existing variant-4 Unicorn barrels). Stored funnels cannot fire.
- fin-funnel.yaw-adjustment-degrees (default 0) applies a user-adjustable
  horizontal correction if a custom model uses a different local axis.
  The legacy model-yaw-offset setting is ignored; this avoids loading a stale
  +90 correction from previous plugin configs.
- Beam damage cap, manual /funnel pack, 4-unit barrier collision and the other
  three variants are unchanged.

## v0.7.21 — Qubeley-inspired long conical bit (variant 3)

- Rebuilt `models/funnel_drone_3.bbmodel` from its 22-cube placeholder as a
  long, tapered purple/magenta bit with a flared bell-shaped tail, tapered
  needle tip, 16-sided rounded cross-section, reflective streaks and a dark
  recessed tail cap.
- The editable Blockbench source and the vanilla-compatible JSON export use
  the same 448 cubes and a dedicated 64×64 texture; both are tracked.
- Added `resourcepack/assets/funnel/textures/item/funnel_drone_3.png` and
  registered it in the item/block atlases. Reapply `/funnel pack` after
  installing the matching JAR and restarting Paper.
- Only variant 3 visuals changed; other models, drone behavior, damage,
  and the ν-fin barrier configuration are unchanged.
- This is Minecraft-model geometry, not a smooth polygon mesh. The curve
  is approximated by narrow sixteen-sided plates and is more demanding
  to render than the old 22-cube placeholder.

## v0.7.23 — Qubeley final bit, offhand target pursuit and shield durability

- Updated the editable variant-3 bbmodel to the user-approved 598-cube model; exported matching JSON and embedded texture.
- Variant 3 keeps the same five formation modes with twelve mainhand bits. Offhand right click locks the nearest live Mob within 24 blocks (or stops when the same target is chosen again); twelve additional visual bits circle the locked target in two rings and fire staggered half-HP beams every eight ticks. Stops on target death, distance, offhand removal, death, world transfer or logout. No player-targeting.
- ν fin barrier and Unicorn shield now absorb at most five attacks or 20 HP of incoming damage, whichever comes first. Each blocked projectile and beam counts once; direct attacks absorbed according to the existing coverage. Shield disengages immediately and displays retract.
- Vanilla model/pack compatibility is checked by CI; the matching new resource pack must be applied with /funnel pack.

## v0.7.24 — Qubeley visual scale

- Variant 3 Qubeley bits in **all mainhand formations and the 12-bit offhand mob-pursuit animation** display at 25% of their previous width, height and length.
- The existing user-approved `funnel_drone_3.bbmodel` and resource-pack geometry are unchanged. No separate pack update is required.
- Change `qubeley.model-scale-multiplier` (default `0.25`) in `plugins/FunnelArmor/config.yml` to adjust just variant 3. Other variants keep the existing `drones.model-scale` value.
- Reload configuration with `/funnel reload`. Existing active offhand attacks may need restarting to apply a changed multiplier; mainhand formations refresh automatically.

## v0.7.25 — Qubeley target-facing bits and organic attack motion

- Corrected the backward-facing Qubeley offhand bit orientation using target-facing yaw without the previous 180-degree reversal and target-relative up/down pitch; the firing bit snaps to a fresh aim on every shot.
- The offhand twelve-bit attack now uses independent smooth seeded trajectories, varying the distance and height around the selected mob; the selected target and 0.5-HP staggered beam logic remain unchanged.
- Removed **spiral** for variant 3 from right-click formation cycling, `/funnel formation` and tab-completion; previously saved spiral settings fall back to orbit. Other models retain spiral.
- Model geometry, texture and the quarter-size scaling from v0.7.24 are unchanged; updating the resource pack is unnecessary for this version.


## v0.7.26 — Aerial WINGS and launch-to-target movement

- Variant 3's twelve WINGS bit positions are now loosely scattered at staggered heights around the player's shoulders and above their head, with separate forwards/backwards offsets and slight hover movement. Other variants' WINGS formations are unchanged.
- Offhand activation snapshots the player's location. All twelve Qubeley bits spawn around the player at distinct shoulder/back launch points, then fly to their orbiting mob positions on curved, smoothly eased flight paths with short per-bit departure delays. The last unit finishes deployment after roughly 35 ticks (1.75 seconds).
- Repeated 0.5 HP beams start only after all twelve bits have arrived; existing target selection, tracking, gun aiming, and organic orbital motion remain in place. Models and resource-pack contents are unchanged.


## v0.8.0 — Aerial gameplay (initial runtime implementation)

The approved models under \`models/aerial_*.bbmodel\` are **not** vanilla
Minecraft JSON item models. Aerial combat is now implemented in an isolated
\`AerialCombat\` module; the temporary client item models are explicitly
placeholders until a compatible BBModel free-mesh renderer/export pipeline is
integrated. **Do not treat the temporary asset geometry as the approved final
appearance.**

- OP: \`/funnel aerial give [player]\`. Players: \`/funnel aerial status\`.
- Main hand: 11 independently animated displays with irregular motion,
  random-tick hostile-Mob detection and 0.5-HP automatic beam shots.
- Offhand + right-click: Escutcheon mode with an assembly transition.
  Protects from frontal physical/projectile damage. Breaks after 5 hits
  or 20 HP absorbed; default 200-tick cooldown. Manual dismissal is allowed.
- Main hand + sneak + right-click: toggle GUND-bit Rifle assembly.
  Each ordinary right-click fires one stronger 1.5-HP beam, 5 shots total.
  Empty magazine or manual cancellation starts a 200-tick cooldown.
- Both-hand controller conflicts give priority to the offhand shield,
  so one click cannot activate two modes simultaneously.
- Death, disconnect, world change and plugin disable remove active displays.
- Existing four funnel variants and their mechanics remain separate.

Settings: \`aerial.*\` in config.yml. A vanilla-Paper preview represents
assembly with 11 custom ItemDisplays and a temporary assembled display.
**Approved 3D mesh rendering, exact part-to-part transformation, and in-game
visual verification remain outstanding.** The BBModels are preserved, not
modified or claimed to be usable as vanilla models.

### Aerial approximated source-derived item models

The resource pack additionally includes **11 different Aerial bit visual models**, a shield model, and a rifle model, all derived from their approved BBModel sources. Each free-mesh part is approximated by a bounding cuboid, retaining the source element's sampled palette material. The approved BBModels remain untouched. This is a **low-fidelity preview**, not lossless free-mesh rendering. Unchanged source meshes still require a compatible runtime/exporter for full detail.

### Aerial flight and orientation calibration

Aerial's eleven bit display positions use `AerialFlightMath` (world-space
player-relative offsets). Switching between autonomous flight, shield formation,
and rifle formation interpolates over `aerial.assembly-ticks` rather than
teleporting the bits directly. The selected firing bit briefly aims at its target.
The assembled rifle beam begins near the rendered muzzle instead of the display
center. Orientation and emitter position are configurable through
`aerial.rifle-yaw-offset-degrees`,
`aerial.shield-yaw-offset-degrees`,
`aerial.bit-yaw-offset-degrees`,
`aerial.rifle-muzzle-forward-offset` and `aerial.rifle-muzzle-up-offset`.
Unit tests cover formations and interpolation; **the actual orientation,
visual scale and bit-to-cube mesh approximation still require a live Paper
server visual test.**

### v0.8.2 Controller input fix and compatibility diagnostics

- Restores right-click-air handling for Aerial equipment even when Paper
  initially marks a no-vanilla-action click as cancelled. This is required
  for LEATHER_HORSE_ARMOR controllers.
- Sneak+right-click in the main hand now selects rifle transformation even
  when both hands hold Aerial controllers. In rifle mode, normal main-hand
  right-click fires. Offhand right-click toggles the shield in other modes.
- Other four funnel variants keep their existing interaction logic.
- OP-only `/funnel diagnose` displays both held item models, the
  persistent-data keys identifying controllers, the recognized old-funnel
  variant, the last observed player resource-pack event, and the server pack
  hash. This is intended to distinguish missing item tags from client
  resource-pack loading problems.
- Previously approved fin / heavy / Qubeley / Unicorn asset files remain
  unchanged by this update. If the old visuals differ, check `/funnel
  diagnose`, `/funnel status`, `/funnel pack`, and client latest.log
  for pack errors. An in-game rendering check is still needed.

### v0.8.3 — Fin barrier retraction and legacy inventory icon framing

- Fix variant 1 (Fin Funnel) offhand right-click **retraction**: the
  guard membership is now actually removed on its second toggle.
  This permits `deploy → retract → deploy`, and preserves the
  existing glass and shield retraction animation. A new unit test verifies
  toggles and independence between players.
- `/funnel barrier` shares the same corrected toggle implementation.
- Reframe **inventory GUI only** for the original heavy (variant 2),
  Qubeley (variant 3), and Unicorn shield (variant 4) weapon item icons.
  Variant 3's long Z-axis model previously extended beyond the normal
  icon frame; it now uses a side-facing view with lower GUI scale.
  Variants 2/4 have separately tuned GUI scaling and centering.
- The **elements, texture references, in-world ItemDisplay fixed and hand
  transforms**, and all four original combat implementations are unchanged.
  The fin icon is unchanged. Unit tests assert all four original model
  definitions remain packaged with their existing world-scale transforms.
- GUI framing is a code-side correction: final appearance still requires
  a client test with the new pack. After upgrading the JAR and restarting,
  send the refreshed pack using `/funnel pack` and reload client resources.


### v0.8.4 — Official inventory-only sprites (old prototype retired from giving)

The four current controller icons are independent 2D transparent textures:
fin, Qubeley, shield, and Aerial GUND-bit. Inventory controllers now point
to \`funnel_icon_fin\`, \`funnel_icon_qubeley\`, \`funnel_icon_shield\`, or
\`funnel_icon_gund\`. World \`ItemDisplay\` drones retain the approved
\`funnel_drone_*\`, \`aerial_bit_*\`, shield, and rifle 3D item models.

Every 40 ticks, online player storage and offhand controller item-model
components are migrated to the new official icons **without altering PDC,
formation settings, item names, or abilities**. Old prototype variant 2 is
no longer offered by \`/funnel give\`, but previously obtained variant 2
items are not deleted or broken.

The new \`/funnel give all\` gives the **four current** types (Fin,
Qubeley, Shield, GUND). Individual legacy options are 1, 3, and 4;
\`/funnel aerial give\` remains available. The four icon JSON models
are flat sprites whose first-/third-person hand transforms are hidden,
without affecting hovering 3D displays.

If previously issued icons still appear unchanged, verify the player's
actual ItemModel component with \`/funnel diagnose\`, and the SHA1 and
load status of the newly published resource pack.


### v0.8.5 — Hand-equipped Aerial shield and beam rifle; restored 3D inventory icons

- Restore 3D references for the three approved legacy controllers:
  Fin \`funnel_drone_1\`, Qubeley \`funnel_drone_3\`, Unicorn shield
  \`funnel_drone_4\`. The Aerial controller now uses the 3D
  \`aerial_bit_01\` model. Previously issued inventory items are migrated
  by the existing PDC-preserving icon update; the discarded 2D icons are
  not needed for gameplay.
- The 11 Aerial bit meshes now use **per-piece ItemDisplay scaling**
  calculated from their individual dimensions. The intended longest side
  is approximately 0.8 world blocks per bit. The server can tune the
  multiplier at \`aerial.bit-size-multiplier\`.
- Offhand normal right-click with a GUND controller transforms that same
  held item into a **real vanilla SHIELD** with the approved
  source-derived Escutcheon model. **After transformation, hold
  right-click to raise/guard** (normal vanilla shield-use pose).
  **Sneak + right-click with offhand shield retracts** it. The shield
  still has 5-hit / 20-HP durability and cooldown, and the custom
  interception now requires native blocking pose.
- Main-hand sneak + right-click transforms the same GUND controller into
  a **real vanilla BOW** using the source-derived GUND-bit Rifle model.
  It is visible as a held main-hand weapon. Right-click shoots a
  1.5-HP beam, max 5 shots; sneak + right-click reverts the weapon.
  Vanilla arrow shooting is suppressed for the GUND-tagged BOW.
- The floating duplicate full-size shield/rifle ItemDisplays are removed.
  The separated bits converge and then hide when a held item takes over.
- On disconnect, world change, death, restart, or switching away from
  transformed equipment, temporary SHIELD/BOW items are restored to
  the original GUND controller. No unrelated inventory items are cleared.
- The BBModels in \`models/\` remain untouched, and the in-game JSON
  representations are still cuboid approximations. This feature must be
  validated with a Paper server and client before calling the visual
  alignment final.


### v0.8.6 — Restore approved GUND bit silhouettes in normal flight

The previous Aerial normal-flight exporter converted each source free mesh
into **one huge axis-aligned bounding cuboid**, which erased its tapered
edges, nose, stepped plates, and gaps. This made normal GUND bits look
different from the eleven approved parts inside
\`models/aerial_escutcheon.bbmodel\`.

Re-export all 11 normal-flight JSON item models from those **unchanged**
approved 74 source meshes by taking repeated polygon cross-sections along
each part's main longitudinal Y-axis and assembling short cuboids. This
preserves taper and stepped armor much more faithfully than one cuboid per
mesh. All 11 pieces remain distinct, with their own colors and proportions.

Only \`resourcepack/assets/funnel/models/item/aerial_bit_01..11.json\`
and tests are changed. The large per-bit in-world scale from v0.8.5,
shield, rifle, animations, and approved .bbmodel files are untouched.

This is still a cuboid-based approximation: native Minecraft item JSON
does not preserve arbitrary free-mesh polygon faces from Blockbench. A
lossless free-mesh pipeline would be required for pixel-perfect fidelity.


### v0.8.7 — Escutcheon replaces the visual model of the equipped Minecraft shield

The GUND Escutcheon is still a **real \`Material.SHIELD\` item** in
the player's offhand, with the same Aerial PDC and custom 5-hit/20-damage
durability rules. The vanilla blocking mechanic, hand-raising animation
and collision/blocking logic are preserved.

The item model definition \`funnel:items/aerial_escutcheon.json\` now
switches based on the vanilla \`minecraft:using_item\` condition:
- not guarding: \`funnel:item/aerial_escutcheon\`
- guarding: \`funnel:item/aerial_escutcheon_blocking\`

Both use the same approved Escutcheon 74-part source-derived Minecraft model;
only display transforms differ. Pose and positioning are based on Minecraft's
normal/offhand blocking shield transforms, with a larger (1.9x normal,
2.15x blocking, in third person) scale. Previously this was 1.18x, so
the shield appeared much too small. First-person left-hand transforms
have also been increased to 2.05x/2.25x.

This *only* changes the appearance of the Aerial-tagged shield; it does not
replace \`assets/minecraft/items/shield.json\` or alter ordinary shield
items, the 11 independently flying GUND bits, the rifle, or the approved
BBModel file. Confirm the visual angle/occlusion in first and third person
on a Paper 26.3 client; automated tests cannot assess the final pose.


### v0.8.8 — Re-export the approved Escutcheon source instead of 74 large boxes

The user's supplied \`gund_bits_shield_v03_tight(4).bbmodel\` was
compared to \`models/aerial_escutcheon.bbmodel\`. All 74 source meshes,
their vertices, face definitions, 11 groups and outliner agree exactly.
The discrepancy was the resource-pack model exporter, **not a wrong
source model**.

Reconstructed the shield's packed geometry from the same 74 source meshes
by intersecting each mesh with closely spaced longitudinal slices and
building 677 narrow cuboids. This retains the original tapered rails,
split silhouettes and the central V-shaped armor significantly better
than the previous one-bounding-box-per-mesh export. Both holding and
blocking use this same mesh-derived geometry. The hand model has been
rotated away from the earlier side-on orientation to expose its broad
front plate. First-/third-person holding and blocking offsets have also
been adjusted.

The approved BBModel, normal flight bits, shield durability and
transformation rules are unchanged. **This is still a cuboid approximation,
not lossless polygon rendering**, and in-game orientation and material
appearance need a client check.

The GUND-bit rifle remains based on the approved rifle mesh but is now
larger in the hand: 0.57 → 0.96 first person and 0.60 → 0.98 third person.
Rifle geometry, firing damage, ammunition and cooldown are unchanged.


## v0.8.14: Experimental BetterModel Escutcheon (OFF by default)

- The **original** `models/aerial_escutcheon.bbmodel` is bundled in the JAR and, when the experiment is enabled, copied once to `plugins/BetterModel/models/funnel_aerial_escutcheon.bbmodel` if absent.
- The existing shield mechanics (blocking, HP, input, cooldowns, inventory restoration) remain unchanged. Only the shield appearance is optionally rendered as a BetterModel dummy model near the offhand.
- **Try it:** install BetterModel 3.x; start the server once with `aerial.bettermodel.enabled: true` in `plugins/FunnelArmor/config.yml`; have BetterModel reload its model files or restart after the file is installed, and use the updated BetterModel resource pack alongside FunnelArmor's pack. For existing configs, add the boolean explicitly.
- If BetterModel is unavailable or has not loaded `funnel_aerial_escutcheon`, FunnelArmor retains the old resource-pack shield model rather than hiding it.
- **Instant rollback via configuration:** set `aerial.bettermodel.enabled: false` and restart Paper; this restores the existing resource-pack shield rendering. No Git rollback or file removal required. The copy in BetterModel's models folder is left untouched.
- This is a **runtime visual experiment**, not yet visually verified. The original BBModel has Blockbench free meshes. BetterModel 3.x and Minecraft 26.1+ are required for mesh rendering; actual model ingestion and client pack synchronization must be tested in game.

## v0.8.18 — BetterModel Escutcheon display size and lighting diagnostics

- Optional `aerial.bettermodel.model-scale` defaults to `2.0` and applies a clamped 0.1–8.0 scale only to FunnelArmor's BetterModel dummy tracker. This does not change the approved 74-mesh `.bbmodel`, vanilla Escutcheon rendering, combat behavior, or other drones.
- `aerial.bettermodel.full-bright` defaults to `true`: the dummy tracker requests block and sky brightness 15/15. This is diagnostic; if the mesh remains black, inspect BetterModel's generated client pack and UV/texture mapping. The original texture file remains unchanged.
- A per-deployment server log reports scale, full-bright and viewer count. An unregistered model now logs a warning instead of silently skipping its overlay.
- Existing config files without these two new keys use the same defaults; `aerial.bettermodel.enabled` remains opt-in (`false` in the shipped config) and `hide-vanilla-shield` remains `false`.
- **Test with the offhand GUND-bit controller on the server.** A standalone `/bettermodel spawn funnel_aerial_escutcheon` creates a tracker outside FunnelArmor and therefore does not inherit FunnelArmor's size or lighting settings.
- Re-equip/redeploy the shield after changing the visual settings (and restart Paper when switching BetterModel integration on/off). Keep the vanilla shield visible until the overlay's shape, colors, placement and pack loading are verified in game.

## v0.8.19 — Return exclusively to the standard Minecraft item-model pipeline

- **BetterModel Escutcheon experiment ended.** FunnelArmor no longer uses or depends on BetterModel, spawns a dummy-model overlay, or copies model sources into other plugin folders.
- The **existing vanilla-compatible resource-pack Escutcheon JSON** (idle and blocking poses) is the only equipped shield appearance. The prior hand transforms, 681 fine cuboids, normal blocking mechanics, 5-hit / 20-HP durability, rifle, and other funnel types stay unchanged.
- The obsolete invisible overlay item definitions are removed from the pack, and the obsolete optional BetterModel configuration is removed from the shipped config. Any obsolete `aerial.bettermodel.*` keys in a server's existing config are now ignored and may be deleted.
- `models/aerial_escutcheon.bbmodel` and other approved Blockbench sources are **unchanged**. The historical experimental `models/funnel_aerial_escutcheon_bettermodel.bbmodel` remains in source control only as an unused reference; it is no longer bundled into the JAR. Future visual corrections should edit only the vanilla-compatible resource-pack JSON (or a user-approved model source, if explicitly authorized).
- After updating the JAR, restart Paper, then reapply FunnelArmor's resource pack via `/funnel pack`. BetterModel's generated pack and experimental spawned husk are no longer required by FunnelArmor. If BetterModel is used elsewhere on the server, it may remain installed.

## v0.8.20 — Bit-first Aerial visual preview

A new, opt-in preview based on the user's disassembled physical GUND-bit reference photo is generated from 11 separately authored piece recipes, **not** by splitting an assembled model. See `docs/AERIAL_BIT_FIRST.md` and `tools/generate_aerial_bit_first.mjs`.

OP commands: `/funnel aerial preview <1..11|shield|clear>`. They display one nonpersistent ItemDisplay without changing any live equipment, combat, approved BBModel, existing 11 flying bit models, or the current native shield/rifle visuals. This allows iterative review piece-by-piece before adopting the assembled geometry.

The assembled test shield contains precisely the union of the 11 authored bit geometries (229 cuboid elements); it does not contain the detached dark mounting frame. The existing Aerial palette is reused. In-game visual checks and piece-by-piece approval are still required.

## v0.8.21 — Joined shield rebuilt after reference-photo comparison

The v0.8.20 preview was visibly incorrect: pieces were separated as if still laid out on the table, the outline was too wide, the upper white fins and lower white/grey rails were disconnected, and the yellow/blue/front-face details were too crude.

The **same eleven independent bit recipes** now use compact *joined* positions based on the left-hand assembled shield in the user-provided image, while the detached right-hand parts remain the references for the individual bit contours. The preview now has 834 cuboid surfaces and an overall height/width of about 3.16. The large white panels use the brighter reference white texture tile, and the bits gain narrower/tapered edges, colored bevels, vent detail, and small blue nozzle rings. Tests guard the joined outline and keep the 11-part union invariant.

This is still an unapproved **preview**, not a replacement for the existing shield, rifle, in-flight bits, or any BBModel source. The existing `/funnel aerial preview 1..11|shield|clear` commands still work. User acceptance requires a new Minecraft screenshot.

## v0.8.22 — Visual reference alignment for the bit-first preview

The **second user reference image** (front-on stylized 3D assembled shield) takes precedence for the joined silhouette; the third photo defines the eleven separate components. We reauthor the 11 bit recipes (rather than editing an existing assembled shield), sharpen the upper white fins, expose three blue-core apertures, elongate the white center nose, compact the blue shoulder/gold vents, widen the lower white armor into panels with blue outside trim, and inset the grey inner blades with cyan lines. Redundant face layers causing horizontal striping are removed. This remains a **preview only**; the actual equipped shield, original bit models, rifle, and approved BBModels are unchanged.

## v0.8.23 — Sharp-shell Escutcheon preview

The 0.8.22 test showed the widened lower white shells becoming bulbous and rounded. This version restores the angular 0.8.21 proportions and narrow edge, retains the three raised core apertures, thin upper fins, pointed longer nose, gold vents, inset grey rails and blue outline, and removes overlaid white face strips that created zebra-like shading. It retains the 11 separate bit recipes and their derived shield assembly. This remains **preview only**; existing production shield, rifle, flying bits, combat code and approved BBModels are unchanged. Requires in-game visual review.

## v0.8.24 — Narrow internal gaps and reduce banding

The 0.8.23 in-game screenshot showed large voids between the white outer plates, exposed charcoal blades, and central crest. In the new preview, the **inner** edge of both white side armor bits extends toward the center without moving their sharp outside edges outward (avoids the bulbous 0.8.22 shape). The inner charcoal elements rise closer to the central V crest and the blue shoulders become smaller and closer together. Long uninterrupted white front panels conceal horizontal row seams. All 11 parts remain independent; the assembled preview is their exact union. The live shield, autonomous flying bits, rifle, battle behavior and original approved BBModels have not been changed. Minecraft in-game visual approval is still pending.

## v0.8.25 — White nose and blue shoulder detail pass

The **0.8.24 assembled preview silhouette is preserved**. Only standalone GUND part 04 (central white nose) and mirrored 05/06 (blue shoulders with gold vents) were updated: the nose now has a sharper six-station pointed front outline, two long side facets and a restrained white vertical ridge; shoulder bits have tapered, layered blue armor and a compact diagonal gold cartridge. The other eight generated part model JSON files are byte-identical to 0.8.24, and no 11-part placements moved. This is still isolated to the OP preview; existing armed shield, original BBModels, rifle, automatic bit visuals and combat logic remain unchanged.

## v0.8.28 — Taper the blue-to-white shoulder join (preview only)

The 0.8.27 reference screenshot showed an overly rectangular connection. Both blue shoulder bits 05/06 are now narrower and taper at their lower edge, moved 0.12 model pixels toward center and 0.11 up. The white shell connector on bits 07/08 is replaced with a three-stage diagonal tucked joint and a reduced cobalt seam. Only bits 05/06/07/08 and the assembled preview shield change; the rear grip, other seven bit models, the approved BBModel files, real equipped shield/rifle, and combat logic are unchanged. In-game visual approval remains necessary.

## v0.8.29 — Blend the white shell into the blue shoulders (preview only)

Following the 0.8.28 in-game screenshot, three narrow, diagonally stepped *inboard* fairings are added to white bits 07/08 just below and behind blue shoulders 05/06. This reduces the triangular see-through gap while preserving the shield's total width, length and rear grip. The other nine standalone bit geometries, central nose, accepted BBModels, equipped production shield/rifle and all combat mechanics stay untouched. Preview geometry still needs in-game acceptance.


## v0.8.30 — Reference-guided angled shoulders and tighter inner armor (preview only)

The user-authored model is the appearance reference; the Gunpla photo explains the eleven independent parts. The supplied in-game screenshot showed upright block-like shoulders, blunt central plates, and an open lower center. This pass angles shoulders 05/06 by mirrored vanilla 22.5-degree Z rotations, replaces their yellow stair strips with recessed rectangular vent frames, sharpens nose 04 and crest 09 with a blue V under the nose, and brings tapered inner bits 10/11 toward a narrow center seam.

Core/upper bits 01–03, outer white bits 07/08, all five rear grip elements, approved BBModel sources and production equipment are unchanged. Rotated standalone bits use rendered bounds for centering; assembly translates both geometry and rotation pivots. Use `/funnel aerial preview <1..11|shield|clear>` and `/funnel pack` to inspect. Minecraft appearance still needs user validation; this does not replace the production shield.


## v0.8.31 — Stable preview lighting and pointed outer armor

The 0.8.30 in-game screenshot showed dark white armor and blunt lower ends. OP-only `/funnel aerial preview` displays now override block and sky light to 15/15; combat displays continue to use world lighting. White outer bits 07/08 taper to narrow lower tips, with finer slices limited to their ends, and include three slim inner lap joints behind the nose/crest connection. The joints reduce open space while remaining part of each independent bit.

Other nine bit models, overall width and height, approved BBModels, production equipment and the five rear grip elements are preserved. Recreate an existing preview after installing the JAR and requesting `/funnel pack`; lighting and appearance still need Minecraft validation.

## v0.8.32 — Assembly placements only

Based on the 0.8.31 Minecraft screenshot, **only the join positions** in `tools/generate_aerial_bit_first.mjs` have changed. Grey independent bits 10/11 shift from X=±0.52 to ±0.72, move 0.11 up and 0.06 rearward, changing their central seam from 0.04 to 0.44 model pixels. Blue shoulders 05/06 shift inward 0.08 and down 0.14. The central nose 04 moves up 0.08 and rearward 0.02; the white crest 09 moves down 0.10 and forward 0.02.

The eleven standalone models (including all profiles, rotation angles and colors) are byte-for-byte unchanged, as are the 5 rear hand-grip cubes and the shield's outside bounds. No production models, BBModel source, game mechanics or equipped shield were changed. Preview only: `/funnel aerial preview shield`. Visual confirmation in Minecraft is pending.

## v0.8.33 — Placement-only white outer armor adjustment

In the 0.8.32 Minecraft screenshot, grey bits 10/11 are visibly separate as intended, but white side armor 07/08 leaves small daylight triangles beneath the slanted blue shoulders. The assembled positions of white armor 07/08 are moved 0.08 inward and 0.14 upward, keeping the standalone bits unchanged. This is exclusively an assembly **translation**: all 11 independently generated parts, their rotations, faces, colors, the five-piece rear grip and other nine placement transforms are preserved, as are production models and approved BBModels. The overall assembled width is slightly narrower. In-game visual approval still pending.

## v0.8.34 — Placement-only blue shoulder adjustment

After the 0.8.33 in-game screenshot, adjust only the **joined positions** of shoulder GUND bits 05 and 06: each is shifted 0.06 model pixels inward and 0.08 down, keeping the ±22.5° rotation. All eleven standalone bit models, the white outer plates, central nose and crest, the now-separated gray inner blades, and the shield-only rear grip remain identical to 0.8.33. The prototype remains separate from the production equipped Escutcheon; no approved BBModel is edited. Screenshot validation is pending.

## v0.8.35 — Production Aerial now uses bit-first models

The eleven live flying Aerial GUND bits use `aerial_v2_bit_01`–`11` with scales normalized to roughly 0.8 block in height. The Aerial controller and its legacy-inventory icon migration now use the bit-first model for bit 01. Aerial shields retain the existing `funnel:aerial_escutcheon` **item identifier** (preserving previously issued items) but its native `using_item` condition now points to the joined bit-first shield or an identical-geometry blocking model with a distinct raised-hand display transform. Gameplay mechanics and rifle are unchanged; legacy assets remain available for rollback.

The white lower outer fins (bits 07/08) now expose cobalt on their outer side faces (west/east respectively), while front, back and other surfaces remain original colors. All geometry/placements (493 shield cuboids including 5 rear-grip cuboids) and approved original `.bbmodel` files remain unchanged. Test flying size, actual shield holding/guarding, side colors and reissued items in Minecraft.

## v0.8.36 — More front-facing and slightly larger equipped Escutcheon

Based on the real 0.8.35 third-person screenshot, only the held shield's normal and guarding `display` transforms were adjusted, both left/right hands and first/third-person. The plate is rotated less steeply backward (X 75° → 65°) and its yaw is turned slightly inward so the front is more visible (left Y 180° → 165°, mirrored right Y -165°). Third-person scale grows from 1.215 to 1.40 normally (~15%) and 1.35 to 1.56 when guarding (~16%). First-person scale grows from 1.21 to 1.34 normally and from 1.335 to 1.49 when guarding.

**No bit geometry, face colors, joining placements, rear handle, flight displays, rifle, GUI/fixed preview pose, item identifiers, or production mechanics were changed.** The normal shield and blocking model still contain the same 493 elements; visual orientation and scale need a fresh in-game check.

## v0.8.37 — Lower the held Escutcheon, pose-only

The real v0.8.36 equipped shield screenshot showed the hand-held model a little too high. Keep all angles and scales exactly as v0.8.36, and adjust only the native item-model **translation Y** in both hands: third-person idle **7 → 5**, third-person guarding **9 → 7**, first-person idle and guarding **3 → 2**. The same positions apply to left/right hands. No geometry, texture, model ID, game behavior, 11 bit models, rear grip, inventory GUI, fixed preview or rifle changes. Test the real shield from the side and front after updating the resource pack.

## v0.8.38 — Escutcheon pose/color, barrier cooldowns, Qubeley timed pursuit

The held Escutcheon is lowered again, without changing item display rotation, scale, bit geometry or rear grip: third-person idle Y 5→3, guarding 7→5; first-person both 2→1. Escutcheon texture colors are gently muted without remapping UVs.

ν fin and Unicorn shield-funnel barriers now acquire independent 200-tick (10-second) cooldowns **when broken** at 5 hits or 20 HP absorbed. Manual stowing is free. Cooldowns remain active across item swaps, death and reconnects in the same server session.

Qubeley variant 3 offhand pursuit requires **sneak + right click** and targets hostile mobs within **8 blocks**. Pursuit runs at most 100 ticks (5 seconds), then 12 bits fly back toward the player for 10 ticks and cooldown lasts 200 ticks (10 seconds) after return. Early cancellation or target loss also triggers return and cooldown. The ordinary non-sneaking offhand click does not activate pursuit.

## v0.9.0 — Twin Buster Rifle: first non-funnel armament

Initial original-asset Wing Zero EW-inspired Twin Buster Rifle implementation. Use OP command `/funnel buster give [player]` to obtain the standalone weapon (a custom-modeled warped-fungus-on-a-stick item), and `/funnel buster status` to check modes and timers.

- **Sneak + right click**: switch the weapon between **two separated rifles** and **joined Twin Buster Rifle**. Each form has its own manually authored resource-pack model; the models do not reuse or modify existing FunnelArmor assets.
- **Separated**: normal right click fires two cyan beams with a short firing interval.
- **Joined**: normal right click starts a 30-tick charge; at completion, one broad high-damage beam fires and the 200-tick cooldown begins. This beam only damages hostile monsters, stops at walls and is independent of other weapons.
- The dedicated item is unbreakable and marked by its own PDC field, so other funnel/aerial interactions ignore it. Interrupting charging by unequipping, changing modes, leaving the world, logging out or dying cancels the shot. Each mode and display can be calibrated from in-game screenshots.

This is the **first Twin Buster Rifle prototype**, not final screenshot-approved geometry. Next in the agreed sequence: GN Sword V, then beam saber (right-click blade extends progressively; damage only after extension completes), then Heat Hawk. Twin Satellite Cannon is on hold.

## v0.9.1 — Rifle size, true independent clicks and richer beam

Updated the two original editable twin-buster BBModels and vanilla item geometry; **100** cuboids in dual and **103** in combined, longer thickened barrels, layered receiver armor, cooling fins, colored power rails, enhanced muzzle, and larger first/third-person scale. The inventory icon and first-person hands use the full dual model, but third-person right hand now uses an isolated right-rifle model, with a virtual left-hand model on observers via Paper's `sendEquipmentChange`. This never changes the player's inventory; an actually occupied offhand is preserved and prevents virtual left-hand spoofing. No client mod or protocol plugin is required.

Separated controls: **left click fires LEFT gun**, **right click fires RIGHT gun**, each with its own 10-tick cooldown; the ordinary melee damage from these clicks is blocked. Right click with Shift still joins/separates the rifles. Third-person left-shot offhand swing and each muzzle's flash provide recoil cues. Combined right click starts a 1.5-second charge; multi-layered white/cyan/blue luminous rings and electric arcs build a bright thick beam, with muzzle charge and impact effects. Actual damage, wall stops, charge and cooldown remain otherwise unchanged. The white/middle/outer particle budget is configurable to avoid excessively dense multiplayer effects.

See `models/twin_buster_rifle_*.bbmodel` for the updated editable models. These are original assets, not community downloads. In-game screenshot validation is still needed for exact first-person alignment.

## v0.9.2 — independent rifle hands and shot reliability

Replace the old observer-only fake equipment with an explicitly marked, temporary, display-only left-rifle item actually equipped in the **empty** offhand during split mode. This is necessary for the player's own third-person F5 and first-person views. The right-hand split model now contains only the right rifle; the left gun is rendered by the normal Minecraft offhand. Existing non-empty offhands are never overwritten. The temporary item is removed on switching, changing hotbar slots, logout, death, world change, plugin shutdown and startup recovery. Inventory clicks, swaps and drops of this temporary display are blocked, and it is filtered from death drops.

Use Paper PlayerArmSwingEvent, checking getHand()==HAND, to ignore the left-arm swing generated by the plugin itself. Preserve left-click-block/air input fallback and right-click-only right shot. Independent per-hand cooldowns remain. Firing failures now log full server exceptions and display an actionbar error; a cancelled charge displays the reason. No other funnel logic is touched.

## v0.9.3 — Paper 26.3 FLASH particle compatibility

Fix Twin Buster Rifle left/right muzzle flashes, combined muzzle flash and impact flash. `Particle.FLASH` requires a Bukkit `Color` data parameter on Paper 26.3, so a shared `coloredFlash` helper now explicitly supplies it. Previously the missing color threw an `IllegalArgumentException` before the beam/damage logic could run. Left/right firing, combined charge, cooldowns, damage, shape and resource-pack models remain otherwise unchanged.

## v0.10.0 — GN Sword V and restrained Twin Buster Rifle effects

- New original GN Sword V with **four item models and editable .bbmodel files**: sword, rifle, Buster Sword and Buster Rifle. Six individually modeled GN Sword Bits orbit while separated; they are folded into the buster weapon geometry in both buster modes.
- `/funnel gn give [player]` (OP) grants a self-contained GN Sword V. Main hand: **Shift + right click cycles** Sword → Rifle → Buster Sword → Buster Rifle. Right click executes a sword sweep or GN beam. Sword hits support ordinary left-click melee, with separate buster damage and range. All effects are scoped to non-player mobs.
- Twin Buster Rifle: migrate previously issued warped fungus on a stick controllers into **FEATHER** to avoid vanilla right-hand use animations; the attack swing may still be client-predicted. Keep item PDC and mode. Reduced camera-adjacent FLASH/bright dust/electric sparks. Combined beam retains layered blue/cyan/white particles but now adds spaced `SONIC_BOOM` particles along the beam and at impact. No extra damage from the sonic particle; projectile and cooldown mechanics unchanged.
- All new resources are packed automatically, and all existing funnel and Aerial models stay untouched. Client resource pack is required; no client mod or downloaded community model.

## v0.10.1 — GN Sword V: complete original model redesign and purple/black missing-model fix

The former GN Buster Rifle used a cube ending at Z=32.1, exceeding Minecraft model coordinate maximum 32. Its item-model reference (`#0`) and source PNG were valid; the **out-of-bounds mesh** was the root cause of the black/magenta model. The redesigned model constrains all cuboids inside the supported [-16,32] limits, and unit tests check these bounds automatically.

All five original GN Sword V shapes were rebuilt with multi-layered titanium blade surfaces, cobalt/indigo mechanical panels, ribbed handles, GN emerald emitters, panel rivets, vents, layered railgun receivers, machining, silver cutting bevels, and physically interlocking six-bit buster arrangements. Source `.bbmodel` files and compiled item models are synchronized and each model has a **dedicated 64×64 hand-authored procedural mechanical material atlas**, instead of the previously flat shared 128×16 swatch strip.

The models preserve their existing item identifiers, Java mechanics, six orbital bits and four attack forms. No community assets or client mods are used. Test the new item forms in Minecraft and request positional tweaks with first/third-person screenshots.

## v0.10.2 — GN Buster Sword single-blade silhouette

**Only the GN Buster Sword** model and its corresponding editable Blockbench source were rebuilt. The previous six sword bits spread into long parallel prongs, obscuring the blade and resembling a multi-barrel apparatus rather than a sword. This version has a single silver cutting blade running continuously from the reinforced hilt through a gently narrowing center to **one central apex**. Three left and three right GN Sword Bits form overlapping, physically interlocked side armour and subsidiary cutting facets, progressively migrating inward rather than terminating as six competing points. Recessed emerald GN emitters follow the blade centerline; the dark navy armor, silver/blue palette, and original dedicated texture are unchanged.

The editable `models/gn_sword_v_buster_sword.bbmodel` and game resource model `resourcepack/assets/funnel/models/item/gn_sword_v_buster_sword.json` share identical cuboid geometry (264 elements). Automated tests check strict blade narrowing, centered apex, all six grouped GN bits, valid coordinates and Blockbench-to-pack parity. This is a geometrical silhouette correction; display transforms, item IDs, modes, combat logic, and the other four GN Sword models are unchanged.

## v0.11.0 — double-sided GN Buster Sword, Beam Saber and Heat Hawk

- GN Buster Sword model is now **exactly symmetric front-to-back** about local Z=9.22: both sides have the same mechanical plating, silver cutting bevels and green GN energy lines. Its single converging tip and six grouped GN sword bits stay intact. Both source BBModel and packed item model share the resulting 458 cuboids.
- Beam Saber is a new self-contained melee weapon with five independent original visual models, including the hilt-only state. **Right click** begins an approximately 12-tick staged extension (four stages, default three ticks each). Only when completely extended is melee damage applied; retracting and collapsed handles cannot damage mobs. Right click while active retracts it. The state resets on weapon swap, logout, death, world travel and dropping the weapon.
- Heat Hawk is a new original dark-metal axe with cold and heated item models and standalone textures. **Right click** toggles red-orange heat mode; its low-density warmth sparks, stronger melee damage and brief target ignition only occur when heated. Unheated it retains normal melee damage.
- Both weapons use inert feather-based custom items (no right-click vanilla item use), fully separate persistent data tags, no PvP, configurable stats, and OP-only grant commands `/funnel saber give [player]` and `/funnel hawk give [player]`. `/funnel saber status` and `/funnel hawk status` report current states to players.
- Java 25 / Paper 26.3, no client mod. Original Blockbench projects and item assets are under `models/` and `resourcepack/`. Existing funnel, shield, GN Sword V and Twin Buster systems are not otherwise altered.

## v0.11.1 — reference Heat Hawk crescent + bright GN Buster Sword on BOTH faces

This release changes **only the GN Buster Sword model**, both Heat Hawk models and their Blockbench sources/textures. The other funnel systems, Beam Saber and weapon damage/interaction logic are unchanged.

- GN Buster Sword: reconstructed from commit `4afa5b1` (the original 264-element single-sided geometry). The positive-Z **silver/emerald primary blade surface**, not the negative-Z dark/navy backplate, is retained and mirrored to both sides around local Z=9.22. Now both front and back show the polished silver cutting blade, bright GN green central conductor and six integrated bit assemblies; silhouette, one-tip taper, model transform and item ID remain the same. All 440 cuboids are paired and symmetrical.
- Heat Hawk: wholly rebuilt as an industrial crescent axe informed by the user's supplied military mecha weapon reference. 16 overlapping arced blade strips create a distinct concave inner edge and strongly curved 3D convex cutting tip. The bulky shaft has 13 ribbed grips, heavy metal counterweight, bolted circular rotary hinge, ventilated engine housing, and a loop of alternating segmented cooling-hose collars. Both variants have **identical 290-cuboid shapes**. Unheated steel is muted gunmetal/silver; the activated blade graduates from charcoal/dark ember through orange and gold into restrained yellow-white near the outer cutting edge. Two updated original 64×64 texture atlases. Not a copied third-party model.
- Source `.bbmodel` files are synchronized with resource pack models, no element outside the supported [-16,32] coordinates. Regression tests verify front/back symmetry, GN sword taper, cold/hot matching meshes and the distinctive crescent, hub and hose.

## v0.12.0 — GN Buster Rifle / twin GN Swords reference-based redesign and 90° held orientation

- **GN Buster Rifle:** replaced the previous massive single dark cannon with a slim, primarily blue/white/steel receiver, articulated armour shells and, crucially, **two separate long emerald-green prongs** extending from the barrel. Original 64×64 swatch texture and BBModel are updated.
- **GN Sword V standard sword form:** redesigned as a pair of silver/gray gunblades with layered steel panels, rifle muzzle, blue ergonomic handle, and a broad under-barrel clear-teal cutting blade, based on the user's Metal Build Seven Sword/G reference. The main item remains in the main hand; a second, nonpersistent ItemDisplay follows the left hand. This visual helper **never changes or duplicates the real offhand inventory item** and is cleaned up on logout, death, item switch, world change or mode change. Mechanics and the six separately orbiting GN bits are preserved.
- **90° orientation:** the GN Sword is lifted to a vertical blade pose by changing held display X rotation to -90°, while the GN Buster Sword's visible front/back face is rotated +90° about its long Y axis. The already-approved silver-and-green symmetrical GN Buster Sword mesh is left untouched.
- Both new models and editable BBModels have matching cuboids, valid [-16,32] element coordinates, packed textures, detailed mech geometry and explicit regression tests. All other weapons and cooldowns are unchanged.


## v0.12.1 — Correct the visible dual GN Sword's left-hand pose

- The secondary GN Sword is rendered as an ephemeral `ItemDisplay` with its existing PDC cleanup marker, never as a physical inventory/offhand item. Its previous vector offset placed it on the **player's right** side, where it could overlap the actual main-hand sword. The corrected offset is on the **left** side, relative to the player's body yaw.
- The helper now uses the resource-pack model's `thirdperson_lefthand` transform (which already incorporates the approved -90° X rotation) instead of `fixed`; remove the duplicate -90° pitch applied to its world entity. The pair is intended to point along the same blade orientation.
- No GN sword cuboids, BBModels, texture files, item IDs, attack modes, cooldowns, actual offhand inventory contents, or other weapon systems change. Automated regression checks lock the left-side placement and prevent double rotation. Check the third-person F5 pose in Minecraft after updating JAR and resource pack; client-side rendering cannot be verified by unit tests.

## v0.12.2 — GN dual-wield world pose / sleek twin-prong Buster Rifle

- The second GN Sword is an ephemeral world-space `FIXED` ItemDisplay, not a native
  third-person hand transform applied to a free entity. It follows the player's
  **left** side with a forward grip anchor and a level pitch; its fixed preview
  scale is reduced. The physical offhand inventory is never touched.
- GN Buster Rifle is reshaped in **both** the original editable BBModel and packed
  item JSON: the receiver is compressed across X/Y, the rear stock shortened,
  and the two separated emerald prongs lengthened in proportion, with matching
  stepped tapered green tips. Decorative fittings and UVs remain synchronized.
- GN Buster Rifle first-/third-person hand transformations use an 85-degree
  forward-carry X rotation and a reduced scale instead of the previous massive
  vertical stance. Inventory appearance stays independent.
- No GN Buster Sword shape, other approved model, shooting damage/cooldown, or
  combat behavior is changed. Regression tests check left-hand display and
  source/pack cuboid parity. Real F5 and first-person screenshots are still
  required before visually approving the new pose.

## v0.12.3 — Grip-correct GN swords and reference-length twin green blades

- GN Sword's first- and third-person hand transforms now run longitudinally forward
  instead of pointing the green cutting blade up or down. Both native hand poses
  compensate for the exact rear grip location (model Z about -7) with an approximately
  12–14-model-pixel Z translation. A second sword remains a world-space ephemeral
  FIXED ItemDisplay, anchored to its blue/gray grip beside the player's left arm
  instead of to the overall model center. The actual offhand inventory is untouched.
- GN Buster Rifle third- and first-person pose now uses 0 degrees X (previously +85
  degrees, pointing the front of the rifle downward), and rear-grip Z offsets and
  smaller hand scales. Both blades are forward rather than under the player.
- The editable Buster Rifle BBModel and item-pack JSON have been rebuilt together.
  Two green GN cutting edges now begin at the armored receiver around Z 12.4 and
  extend into individual slim needle points at Z 31.94. Each has twenty gradually
  narrowing sections and six cobalt dorsal plates at the root. Old square-ended
  emitter pieces were shortened to remove blunt protrusions.
- Original source UV/material mapping retained, all 233 elements match between
  BBModel and game pack, and all cuboids stay within [-16,32]. No changes to
  approved GN Buster Sword V, other equipment mechanics, or attack damage. A live
  F5 screenshot is still necessary for final pose validation.

## v0.13.0 — Double-O GN Sword II and Qan[T] GN Sword V separation

- `/funnel gn2 give [player]` grants the independent double-GN-Sword-II item.
  Shift-right click switches both visual swords from Sword to Rifle mode.
  The real item remains in the main hand; a temporary ItemDisplay represents
  the left-hand sword and does not replace a real offhand inventory item.
- `/funnel gn give [player]` continues to grant the Qan[T] GN Sword V
  (alias `/funnel gnv give [player]`). Previously granted Sword V items
  retain their PDC and 4-mode Sword/Rifle/Buster Sword/Buster Rifle states,
  including all six orbiting GN Sword Bits. It now displays only one sword.
- Independent editable BBModels and game models are registered for both
  GN Sword II Sword/Rifle states. The prior blue-and-teal twin gunblade design
  is kept for II, with grip positions rebased nearer the model pivot.
  Qan[T] GN Sword V is a separately sculpted one-handed white/cobalt
  GN Sword with one emerald cutting edge.
- The Qan[T] Buster Rifle has a shortened rear receiver to bring its grip
  toward the hand pose, two separated long tapered GN cutting edges and
  additional cobalt armor along their dorsal surfaces.
- Existing dedicated texture palettes are reused, no community assets,
  and GN II/V cooldowns and PDC keys are separate. Visual poses still
  require a client-side F5 and first-person check after installing the pack.

## v0.13.1 — Qan[T] four-mode geometry/detail and grip pass

This release modifies only four Qan[T] GN Sword V forms, with
one-to-one editable Blockbench (.bbmodel) and resource-pack cuboids.

- **GN Sword V (single sword):** replaced generic slab appearance with
  layered white shoulder clamshells, asymmetric cobalt covers, engraved
  GN capacitor seams, sharpened green edge bevel, receiver fasteners,
  and a textured rear grip. The long blade is placed forward via the
  first-/third-person hand transforms.
- **GN Sword V Rifle:** reshaped the front emitter using tapering
  section geometry and retained the sword-conversion joint, with
  gunmetal cooling slots, white multi-layer shells, cobalt receiver
  armor, green focus channels and grip knurling.
- **GN Buster Rifle:** widened BOTH broad green cutting wings while
  making each finish in an individual fine point, added 2-sided
  highlight bevels, articulated blue dorsal plating, white receiver
  shells, GN capacitance panels, mounting locks and grip details.
  The combined weapon is held higher with its twin edges toward the front.
- **GN Buster Sword:** kept the previously approved *single central*
  blade and all six Sword Bit groups. Added front/rear axial engravings,
  visible metallic seams, emitter joins and tiny condenser detailing
  without changing its proven taper/point silhouette.
- No changes to the Double-O **GN Sword II** dual-weapon subsystem,
  other funnels, combat damage, UUID ownership or real offhand items.
  Mechanical shapes use only authored editable BBModels; no community
  models or replacement screenshot assets.
- Display rotations/translations are initial grip-oriented settings
  informed by provided in-game screenshots. Full visual sign-off
  still requires live first-person and F5 checks.

## v0.13.2 — Qan[T] reference-image silhouette rework

The four user-selected concept screenshots are **visual targets**, not
literal converted meshes. The editable Blockbench and Minecraft item JSON
models were each sculpted together rather than only changing screenshots.

- **GN Sword V:** reduced the original massive white rectangular receiver
  and green slab to inset structural spines, and built a white/cobalt
  stepped asymmetric chassis around an illuminated GN condenser.
  Added a thick-to-thin stepped emerald blade with side beveling.
  The dark ribbed hilt remains separate from the cutting blade.
- **GN Sword V rifle:** reduced two oversized solid rectangular receiver
  volumes and replaced them with recessed dark inner structure, individual
  white armor ribs, cobalt upper rails, cooling slots, and a narrowing
  green-emitter muzzle that reads as a sword converted into a rifle.
- **GN Buster Rifle:** expanded each of the existing 25 emerald cutting
  sections to a broad, three-dimensional GN blade and added a long tapered
  cobalt/white armored housing to each, leaving two separately visible
  pointed green tips. The central receiver, real grip, and condenser
  remain mechanically distinct from those blades.
- **GN Buster Sword:** added face-paired sapphire blade-shells, inner
  emerald channels, GN blade-tip details and all six bit couplers.
  Preserved the existing front/back mirror shape and color, centered
  single main blade and monotonically narrowing silhouette.
- The distinct GN Sword II system and all other weapons, funnels, combat
  characteristics and player offhand inventory are unchanged.

Automated checks cover geometry parity, bounds and preserved
symmetry, but **cannot certify pixel-for-pixel likeness to an image**.
After installing the new JAR, refresh the resource pack and capture
front/side/first-person poses for physical grip alignment checks.

## v0.13.3 — silhouette-first GN Sword V revision

Feedback on the prior F5 screenshots showed that hundreds of small
cuboids still made the GN Sword V resemble an iron or a rectangular slab.
This iteration prioritizes coherent silhouette over raw cube count:

- The **single GN Sword V** has been rebuilt rather than decorated.
  Its 348 previously overlapping cuboids are replaced by 206 carefully
  grouped details: a compact rear blue/dark grip, recessed mechanical
  chassis, stepped asymmetric white/cobalt panels, a visible green
  condenser, and one broad green crystal edge narrowing into a point.
- The **GN Sword V Rifle** now has a shorter physical handle, shorter
  box-like front barrel pieces, reduced white shell width and stronger
  exposed cobalt rails. The hilt moves closer to the held hand.
- The **GN Buster Rifle** green cutting planes are narrower/thinner,
  with wide blue sword-bit shells above them and two separated emerald
  tips. The handle has also been shortened and its in-hand translation
  raised; the blue shells are intended to dominate the upper silhouette,
  rather than appearing as a thin rim on solid green slabs.
- The previously approved **GN Buster Sword** remains completely unchanged
  in this pass, including its symmetric front/back colors and six bits.
- GN Sword II and all combat logic, player inventory, and drone behaviors
  are unchanged. Both BBModel source and generated item-model JSON are
  updated together. Resource pack requires refreshing after server restart.

Autotests verify geometry, proportions, asset identity and mirroring. They
cannot verify visual fidelity in Minecraft: inspect each weapon in F5
view and assess its actual grip against the hand.

## v0.13.4 — silhouette-centered GN Sword V and Buster Rifle rebuild

In response to the Nov. 19 Minecraft screenshots, this update changes
the **actual editable .bbmodel geometries and item JSON**, not screenshots.

- GN Sword V: one sword with a dark hand grip near the back, a distinct
  dark internal frame, sculpted WHITE armor and prominent BLUE asymmetric
  top/side carapace. A broad GREEN blade leaves the housing as a real,
  independently tapered edge from z=19.22 to z=31.99 (not an iron slab).
  The source now has 232 purposeful mesh cuboids.
- GN Buster Rifle: rebuild from 778 layered cuboids to 356 separate
  receiver/armour/energy components. The two emerald tips each have a
  20-section sharply tapered outer cutting edge, with a distinct blue
  Sword Bit hood over their proximal regions, white mechanical rim,
  dark inner mounting chassis and genuinely separated prongs.
  The blue armour stops before the long, narrow green tips.
- Grip origins and third-person hand poses were kept attached to the
  weapon, not the green cutting edges. The equipped weapon, PDC tags,
  transformations, all Sword Bits and combat logic remain intact.
- GN Sword II / GN Sword V Rifle / GN Buster Sword untouched. The
  previous symmetric Buster Sword design is preserved.
- The built-in texture atlas is unchanged. Colors still use the existing
  custom PNG palettes, without modifying community assets.
- The target illustrations use smooth light and translucent materials
  that a simple Minecraft item model cannot reproduce perfectly; live
  gameplay F5 inspection is still necessary for a final visual check.

## v0.14.0 — built-from-scratch GN Sword V / Buster Rifle

The two previous Qan[T] models were discarded, not incrementally modified.

- **GN Sword V:** New 142-piece source. The previous blade looked like
  a thin stick or an iron because its large width was almost entirely
  in the model X axis, invisible in common third-person views.
  The blade has a prominent GREEN Y–Z outline, from a 7.45-unit
  broad root at z≈18.5 to a narrow pointed end near z=32.
  Separate WHITE receiver leaves, ROYAL BLUE dorsal covers, an
  exposed condenser, and a compact rear DARK grip are individually
  editable in Blockbench.
- **GN Buster Rifle:** New 252-piece source. Two distinct sword-bit
  emitter branches are offset in X **and** Y to show their separation
  from multiple viewpoints. Each has 20 broad-to-narrow GREEN
  Y-plane blade slices, 22 BLUE armored hood segments and white
  edge mechanical trims. The blue pods end well before the
  emerald tips. Both attach to a narrower WHITE/GRAY receiver and
  a real rear hand grip.
- Third-person display rotations now use oblique yaw rather than
  180°; a strict orthogonal alignment formerly hid the blade widths
  and made two prongs overlap in common F5 screenshots.
- Independent .bbmodel sources and client-model JSON use exactly
  matching coordinates; original palette textures and weapon
  item IDs are retained, and no code or offhand state is changed.
- GN Sword V Rifle, GN Buster Sword, GN Sword II, all mobile Bits
  and every other weapon are untouched.
- New regression tests evaluate *side-visible blade width and
  separation*, grip position, source/pack parity and unchanged
  Buster Sword mirror symmetry, not obsolete cuboid counts.
  This is a geometrical reconstruction, **not a verified 1:1
  photogrammetric reproduction**. Final F5 comparison is required.

## v0.14.1 — GN Sword V / Buster Rifle in-hand orientation fix

After reviewing live Minecraft front and side screenshots, the v0.14.0
models were found to point almost straight down in third person: their local
+Z blade axis had been pitched by 90 degrees around X. The broad green Y/Z
blade profile was also foreshortened behind the blue covers.

- GN Sword V held first-person transforms: X 90 to 17 degrees, Y 155 to
  125 degrees; third-person transforms: X 90 to 12 degrees, Y 155 to
  120 degrees.
- GN Buster Rifle first-person: X 90 to 12 degrees, Y 145 to
  125 degrees; third-person: X 90 to 7 degrees, Y 145 to
  120 degrees. The existing -7 degree roll is retained.
- These oblique forward-carry poses reveal the Y/Z face of the green
  blades rather than tilting the tips into the floor. Both hands get
  matching corrections; no client mod is required.
- All 142 GN Sword V and 252 GN Buster Rifle geometric elements,
  textures, item IDs, PDC data, gameplay, and the approved GN Buster
  Sword geometry/pose are preserved exactly.
- New regression checks cover all four hand displays in both modes,
  including forward projection and floor-pointing prevention.
- This is a held-pose correction, **not final screenshot-approved likeness**.
  Rebuild/restart, use `/funnel pack`, check the updated SHA-1 with
  `/funnel status`, then evaluate front/side/F5 and first-person views.

## v0.15.0 — actual model reconstruction following failed 0.14.1 in-game comparison

The actual v0.14.1 screenshot showed two oversized white cylindrical barrels and
an unnatural sideways/downward pose. This is a substantial new editable model
reconstruction, not a display-angle-only adjustment.

- GN Sword V is now structured around a grip, compact GN hinge/receiver,
  short white mechanical cheek, stepped asymmetric cobalt upper hull and a
  broad exposed emerald crystal blade tapering to a single sharp point.
  The green surface remains visible below its blue dorsal blade guards.
- GN Buster Rifle now has one thin shared central gun receiver with two
  attached, physically separate cobalt Sword Bit assemblies (not two white
  cylinders). Each Bit has a dark mount, blue segmented shell and exposed
  long tapered green emitter blade. White appears primarily as thin trim,
  couplers and detail. The pair is staggered modestly in Y, split in X and
  connected to the central gun.
- All Minecraft model coordinates and UVs were generated directly from
  their respective editable Blockbench cuboids. Both reuse the existing
  original 64x64 palettes and the unchanged item IDs.
- Hand poses were rebuilt for a slight upward forward carry (rather than
  horizontally left or downward): GN Sword V third person [-20,145,0],
  GN Buster Rifle third person [-9,146,-3]. Dedicated first-person
  transforms are [-17,148,0] and [-6,158,-3].
- No changes to the approved Buster Sword, GN Sword II, sword/rifle combat
  calculations, PDC identification or offhand inventory handling.
- These are source-and-pack geometric changes. In-game F5 screenshots remain
  essential; repository tests cannot certify visual reference accuracy.

## v0.16.0 — source-illustration reconstruction / real palette UV correction

This is a second, more precise reconstruction in response to feedback that
v0.15.0 was still mechanically inaccurate and assembled too quickly.

**Reference**: Gundam 00 Qan[T] official weapon-setting illustration
(`https://www.gundam00.net/movie/ms/img/c01a.png`), plus user F5 screenshots.
The official reference is used as a shape/palette guide; no external copyrighted
art/model files are copied into the repository.

Critical discovered error: the previous generative sculpt assigned a texture UV
from the *light gray* region of the buster-rifle palette to pieces named
"blue sword-bit hood". This produced the two white cylinders seen in game.
The correct 64px texture was inspected at individual swatch centers:

- True saturated blue, texture (8,24) ≈ RGB (74,129,208)
- Deep cobalt, texture (56,8) ≈ RGB (48,106,169)
- Green crystal, texture (40,40) ≈ RGB (52,223,136)
- White accents, texture (56,24) ≈ RGB (230,236,232)

Both new model source files explicitly map material UVs to these true swatches;
GN Sword V now shares the Buster Rifle's original cobalt/green 64px palette
instead of its less saturated former sprite. Editable BBModels embed the same
source palette as the one referenced by their packed item JSON. This is intentional:
no other inventory items or source texture files are modified.

Actual editable components:

- **GN Sword V**: 223 named cuboids in 6 groups. Dark rear grip and receiver,
  articulated two-prong cobalt handguard, condenser/joint, SHORT blue nose armor,
  and a long continuous-looking exposed emerald blade with separately modeled
  two-tone bevel edges, conductor lines and distinct sharp tip.
- **GN Buster Rifle**: 454 named cuboids in 9 groups. Central narrow dark
  rifle receiver, real trigger and back grip, two independent mechanical mounts,
  TWO separate cobalt Sword Bit armored shells with differentiated ribbed surfaces,
  and two fully exposed green emitter blades with fine edges. Thin white stripes
  are limited to small mechanical accents instead of the previous long shells.
- The new meshes remain within Minecraft model bounds. Source cuboids, face UVs
  and packed JSON cuboids/UVs are generated from the same material map.
- Right- and left-hand native transforms have their own calibration for
  first and third person. Qan[T] Sword third-person [-26,160,-1], Buster Rifle
  third-person [-11,161,0]. These are starting poses until live screenshot review.
- Existing item model IDs and all item PDC data, combat mechanics, Buster Sword,
  Rifle mode and GN Sword II remain untouched.
- Palette and geometry regression tests cover the previous white-hood error,
  green blade visibility, pack/source parity and preserving the other weapon modes.

**Status**: authored models and CI checks, not visually approved in Minecraft.
Apply the new plugin JAR, restart Paper, use `/funnel pack`, and verify
`/funnel status` SHA-1 before visually judging the model.

## v0.17.0 — integrated Buster Rifle and forward carry after real 0.16.0 F5 failure

The actual 0.16.0 F5 photos showed a severe regression: two blue/green spear
attachments hung nearly vertically in front of the player's legs, visibly
separated from the dark central receiver. Increasing part counts and only
testing positive geometry bounds did not detect this.

A new reference-guided rebuild addresses the underlying arrangement:

- **GN Buster Rifle:** Both L/R Sword Bit assemblies now attach near one shared
  grey receiver. The source centers are ~3.4 pixels apart in X and ~4.1 in Y
  (previously ~7.5 and ~6.2). Real connecting bars, cross bridges, condenser
  details and side-by-side blue shells make a single assembled weapon. The
  compact blue shells terminate before two tapered green exposed tips.
  Thin white pins are details only, not long white barrels.
- **GN Sword V:** The blue fork guard, dark mechanical rifle base, short blue
  socket and one clearly exposed green GN blade are arranged as independent
  parts, with a separate physical rear hand grip.
- **Both:** Held third-person X pitch is calibrated in the positive 36–38°
  range rather than the known-bad negative 11–26° which pointed at the floor.
  Models use right/left first-person and third-person transforms.
  Remaining in-game pose fidelity cannot be proven without F5 inspection.
- The editable BBModel geometry and item-pack JSON are generated with identical
  coordinates and UVs, using the already tested original green/cobalt texture
  swatches. Item IDs, special modes, six GN Bits, other equipment and attack
  logic are unchanged.
- New integrated-shape regression tests enforce two attached bit roots,
  limited tip separation, no long white tubes and positive held-pose pitch.

This release deliberately does not claim screenshot-level approval.

## v0.18.0 — MAN-03 ブラウ・ブロ 腰部メガ粒子砲（手持ちコントローラー）

- `/funnel brau give [player]` (OP / `funnel.admin`) で専用コントローラーを配布。
- コントローラーを **メインハンドに持つ間だけ** 腰の前方左右に連装砲2基、後方左右に単装砲2基（合計4ポッド）を表示。手持ちアイテムを外すと消去。
- ブラウ・ブロの有線砲塔を参考に、銀灰色の角張った砲塔、淡い紫の腰部ジョイント、薄緑色の砲口を新規3Dモデルで構築。モデルは `models/brau_bro_*.bbmodel` と対応する `resourcepack` JSON の両方を用意。
- プレイヤーの水平向きに追従。上下の視線には追従しない。死亡、ログアウト、ワールド移動、手持ち切替、プラグイン停止で表示を削除。
- `/funnel brau status` で装備状態と表示中の砲塔数を確認。
- 設定: `brau-bro.enabled` / `brau-bro.model-scale`。4門とも専用リソパモデルを使用。プラグインのみで動作しクライアントMODは不要（リソースパック必要）。
- 今回は**外観・装着の初期実装のみ**。射撃、ビームダメージ、オールレンジの自律飛行は未実装。
- 既存のフィンファンネル、GNソード、バスターライフル等のアイテム・動作は変更しない。


## v0.19.0 — ブラウ・ブロ：4門の有線射出・帰還

- ブラウ・ブロ手持ちコントローラーをメインハンド保持中、**左クリック**か**しゃがみ＋右クリック**で4基同時にワイヤー付きで射出／帰還を切り替えます。通常右クリックは何もしません。
- 連装砲2基＋単装砲2基は、そのまま既存の腰部砲塔を流用。射出時は体の向きに合わせた前後左右へ飛び、約16tickで滑らかに停止。帰還は現在の場所から逆再生できます。
- 各砲塔の接続部とプレイヤー腰のジョイント間に、灰色の細い立体ワイヤーを**3節ずつ**生成（合計12節）。動く間も各端点を再計算し、軽い垂れ下がりを持たせています。
- ワイヤーは一時的なパーティクルではなくBlockDisplayで表示する実体のある3D表現です。地形のブロックを変更せず、衝突判定も持ちません。伸びた後は保持・追従し、コントローラーの切替、死亡、ログアウト、ワールド移動、プラグイン停止で全て消去します。
- 設定: `brau-bro.extension-distance: 4.2`（2–8ブロック）と `brau-bro.extension-ticks: 16`（4–80tick）。既存の `model-scale` は変更していません。
- `/funnel brau status` で展開状態、砲塔4基、ワイヤー節数を確認できます。古い配布済みコントローラーもPDCが同一なのでそのまま使用できます。
- 射撃・ダメージはまだ実装していません。既存の砲塔テクスチャ／モデルを全く変更しないため、新JARでの描画は従来リソースパックを利用します。

## v0.20.0 — Unified equipment distribution and exclusive /funnel access

- `/funnel give all [player]` gives **10 kinds of equipment**, including the
  previously missing Aerial GUND bits, Brau-Bro tethered waist cannons,
  Twin Buster Rifle, GN Sword V, GN Sword II, Beam Saber and Heat Hawk,
  in addition to the 3 active original funnel controllers (1, 3, 4).
- `/funnel give <1|3|4|aerial|brau|buster|gn|gn2|saber|hawk> [player]`
  gives only one weapon; `gnv` remains an accepted alias for `gn`.
  `/funnel give` without a selection remains shorthand for variant 1.
  The retired prototype variant 2 is not part of the catalog.
- Removed all per-weapon `give` subcommands. For example,
  `/funnel brau give` and `/funnel aerial give` no longer work;
  use `/funnel give brau` and `/funnel give aerial` instead.
  The per-weapon `status` commands and `aerial preview` remain.
- **Command access** for every `/funnel` subcommand (including `status`,
  `pack`, `formation`, `give`) is limited to OP players,
  exactly named Minecraft player `EmeraldREX91`, and trusted server console.
  An unrelated player's LuckPerms `funnel.admin` grant is no longer accepted.
  Unauthorized players receive no completions and cannot run commands.
- This does **not** restrict using already-distributed equipment. The
  controller, combat actions and client resource pack are unaffected.
  OP/EmeraldREX91 can distribute packs to non-OP players with
  `/funnel pack <player>`.
- Uses existing item creation code so PDC identity, item model, lore, weapon
  variants and Twin Buster per-item UUIDs remain unchanged. All ten items
  are delivered in one inventory operation; any overflow is dropped at the
  target's feet rather than discarded.

## v0.21.0 — ブラウ・ブロのワイヤー二重回転・追従不具合を修正

2026-11-23のゲーム内スクリーンショットで、4本の灰色のワイヤーが
プレイヤーの周囲にばらばらの棒として表示され、砲塔まで繋がらない問題を確認。

### 原因
- BlockDisplayの`Transformation`で線分をワールド方向に回転していたが、
  `teleport()`に渡す`Location`がプレイヤーのyawを継承していた。
  その結果、回転が二重に掛かり、ワイヤーが接続点からずれていた。
- 旧コードでは3節ごとの回転・長さ・位置を個別に補間していたため、
  移動中に各節が一時的に切れたり、接続点とずれたりしていた。
- 射出後の砲塔目標位置をプレイヤーの現在方向から毎tick再計算しており、
  プレイヤーの旋回に合わせて砲塔も不自然に回転・移動していた。

### 修正
- 各ワイヤーを**1つの連続したBlockDisplay**として表示。4門につき4本。
- ワイヤー表示エンティティのyaw/pitchを**必ず0**にし、クォータニオン変換のみで
  端点間の方向を決定。端点補間のズレを防ぐため位置/変形の補間も0に設定。
- 砲塔の射出先は射出開始時にワールド座標で固定。プレイヤーが向きを変えたり
  少し動いたりしても、砲塔までプレイヤー相対で引きずられない。
- ワイヤーの腰側端点はプレイヤーに追従し、砲塔側は**砲塔固有のワールド座標**で更新。
  両端の間を1本の連続した直線として毎tick張り直す。
- 帰還時は砲塔が現在位置から移動中の腰へ向かって飛び、元の4か所へ収納。
  途中操作で向きを反転させても、位置のジャンプを発生させない。
- 遠くに離れ過ぎて有線距離が大きくなった場合は自動帰還。
- 元の腰部砲塔モデル・材質・メガ粒子砲4門・配布コマンド
  `/funnel give brau`・OP/EmeraldREX91権限制御は維持。
- 射撃やダメージは未追加。リソースパック変更なし。

## v0.22.0 — ブラウ・ブロ砲塔の追従＋メガ粒子砲射撃

- **メインハンドのブラウ・ブロ・コントローラー**を使います。アイテム配布:
  `/funnel give brau`（OPまたはEmeraldREX91限定）。
- **左クリック**または**しゃがみ＋右クリック**で4基を有線展開／帰還。
- **通常右クリック**で展開中の砲塔からビームを斉射。2基の連装砲は各2本、
  2基の単装砲は各1本、合計**6砲口**から発射します。
- 展開中の各砲塔はプレイヤーの最新位置・向きを目標として動的に追いかけます。
  プレイヤーが歩き、走り、旋回しても砲塔が追従し、腰から砲塔へ伸びる
  **4本の連続したワイヤー**は毎tick更新。即時回転ではなく軽く遅れる動き。
  同一ワールドで大きくテレポートした時は極端に長いワイヤーを避けて隊列へ復帰。
- 射撃照準はプレイヤーのクロスヘアと同期します。実際のビームの開始点は
  **各砲塔の砲口位置**。ブロックとの衝突（遮蔽物）とエンティティ衝突を
  各ビームでレイトレースし、遮蔽物越しにダメージを与えません。
- ビームは青緑のParticle.DUSTの芯＋紫の粒子、砲口のEND_ROD、着弾時の
  ELECTRIC_SPARK。ショット音はガーディアン系効果音。
- 同一ターゲットに複数ビームが当たる場合、Minecraftの無敵時間で
  重複ヒットが消えないよう、合計ダメージを一度だけ適用します。
- 設定: `brau-bro.fire-range: 30.0`、
  `fire-cooldown-ticks: 20`、`fire-damage-per-beam: 1.5`、
  `max-burst-damage: 9.0`、`beam-particle-step: 0.72`。
  射撃はサーバー側で管理され、未展開時は発射できません。
- 既存のモデル・テクスチャ・4門の砲塔の配置は変更なし。
  GNソード、ツインバスター、他のFunnelArmor武装や
  `/funnel` のOP/EmeraldREX91制限も維持します。
- 実機表示は未検証。ビーム角度、照準、ワイヤーの位置は
  F5画像で最終的な調整が必要になる可能性があります。

## v0.23.0 — MAN-03 Brau-Bro, four forward-facing guns in an upper/lower fan

Reworked against the latest player F5 screenshot and their **red front-facing
layout sketch**. The previous deployed topology surrounded the player in four
cardinal directions, with the two single guns extending behind the torso.
This is intentionally replaced with a strictly forward-facing 2×2 formation:

- **Upper left / upper right:** twin-barrel turrets; at the default 4.2 reach,
  local side ±1.28, height **2.84 blocks above feet**, forward **2.78**.
  They hover above the head and slightly nearer the centerline.
- **Lower left / lower right:** single-barrel turrets; side ±1.47, height
  **1.26 blocks**, forward **2.62**. They fan out somewhat wider below.
- All four emitters point almost straight along the player's forward heading
  (yaw offsets -11/+11 for upper, -13/+13 for lower), instead of the
  old rearward-facing ±160° single guns.
- During launch, 4 continuously joined BlockDisplay wires start at the
  **front waist**, extending toward each gun's rear swivel socket.
  Live player movement/turning continues to be tracked with smooth world-space
  pursuit, not four permanently frozen positions.
- The `brau-bro.extension-distance` setting continues to scale the forward fan.
  Values are clamped to 2..8; top/bottom ordering and front-only deployment
  are guaranteed at all configured reaches.
- Shooting remains unchanged: normal right-click fires all **6 physical
  emitters** (2×2 plus 2×1), with each beam now beginning close to its
  new detailed green muzzle. Left click / sneak-right retains deploy/retrieve.
- The unchanged 64×64 original texture atlas is reused so all previously
  distributed controllers and the pack's item model keys remain valid.
  The old cannon cuboids are retained; we add actual editable, detailed
  Blockbench components. Single gun: **37→162 cuboids**; twin: **45→188**.
- New geometry includes stepped light-metal dorsal plates, a violet segmented
  wired rear swivel, angled gray cheek armor, recessed black vent louvers,
  undertray ribs, a machined two-layer gun-metal muzzle, a brass annular iris,
  and **five nested tapered green crystalline nozzle sections per barrel**.
  The twin version retains two independent emitters; the single has one.
- Every new BBModel cuboid, group, face and UV has a corresponding
  resource-pack model entry generated from the same coordinates and atlas.
  The controller item model and all non-Brau-Bro equipment remain untouched.
- Regression tests inspect quadrants/height symmetry, cable anchor, all four
  forward rays, detailed part presence, muzzle taper and source/pack UV parity.

**Status:** Static model and animation code + CI checks; visual fidelity
and on-server follow/aiming should still be reviewed in F5.

## v0.24.0 — 4 identical MAN-03 twin-muzzle wired mega-particle pods

Based directly on the user's marked reference illustration (November 23).
The previous 2 twin/2 single interpretation was visually incorrect. The
**four pods are now the same design**, each with two prominent off-white
elongated conical emitters mounted on a compact deep-blue/purple rectangular
housing. There are **eight firing emitters** in total.

- Rebuilt both editable source models and packed item model JSON **from
  scratch** rather than layering onto the old inaccurate geometries.
  The two historical model IDs are deliberately kept valid and contain
  identical 233-cuboid assemblies; all four deployed pods now use the
  twin-cannon item model for visual consistency.
- Reference design details: square violet armored hull, broad dark side
  cheekplates, inset cooling slits, stamped light-metal rivets, stepped
  iron-gray double front socket, off-white ceramic tapered cones with
  increasingly narrow sections, and a **curved cable neck emerging from
  the top center** of the pod.
- White cones, **not green spear/blade tips**; green particles appear only
  during the mega-particle beam firing visual effect. The existing 64×64
  colored atlas is retained and UVs are remapped to its white/ivory/blue
  swatches. No external model or reference image is bundled into the pack.
- The four previous front-facing deployment positions (upper-left/right
  and lower-left/right) remain unchanged. Both rows are dual-muzzle models.
- The BlockDisplay wire coupling now attaches to the new **top socket**
  (+0.27 Y, -0.04 forward relative to model pivot) rather than an arbitrary
  location behind the lower cannon casing.
- Normal right click fires 2 beams × 4 pods. Both barrels have separate
  traced rays originating about 0.61 blocks forward and ±0.102 blocks to
  each side of their cannon center, matching the new modeled cone tips.
- 8 rays still aggregate damage per target once per volley to avoid normal
  Minecraft immunity frames discarding hits. Default damage: 1.5 per beam,
  max burst 12, 20-tick cooldown, 30-block range.
- Existing left-click / sneak-right deploy-and-retrieve and the hand-held
  controller PDC/ID remain unchanged. Commands retain OP/EmeraldREX91
  restriction and `/funnel give brau` handling. Existing non-Brau-Bro
  equipment is unaffected.
- Additional automated tests check twin-muzzle symmetry for both legacy
  item IDs, source/packed UV parity, 8 distinct muzzle rays, white tapered
  cone tips, raised cable swivel and forward-only deployment.

Note: Test success establishes model/logic consistency, **not a verified
in-game appearance**. Visual pose and cable contact may still need review
from a new F5 screenshot.

## v0.24.1 — fix reversed MAN-03 pod orientation (no new resource pack)

The twin-muzzle BBModel is authored along local +Z: two ivory cone tips point
toward Z=20.82, while the cable terminal sits near Z=7 behind them. Its
`display.fixed.rotation` has Y=180°. Modern Minecraft ItemDisplay rendering
also includes an intrinsic 180° rotation. These two cancel. Previously the
plugin additionally added **+180° to the entity yaw**, incorrectly making the
cannon noses point toward the owner.

- The entity's displayed yaw is now `playerYaw + mountYawOffset` instead of
  `playerYaw + 180 + mountYawOffset` for all four pods, both deployed and docked.
- Beam muzzle world direction and the curved top wire's direction use the same
  `BrauBroWaistLayout.podForward(displayYaw)` helper, removing the previous
  `displayYaw - 180` workaround. This prevents beams spawning behind the
  ivory cone tips and the cable terminating on the wrong edge.
- Canonical expected orientation (before mount offsets):
  owner yaw 0 → +Z; yaw 90 → -X; yaw -90 → +X; yaw 180 → -Z.
- Geometry remains identical (233 cuboids per twin pod); 4 × dual white cones,
  front upper/lower formation, eight particle beams, shooting and follow
  behavior are preserved. No other equipment is touched. No resource pack
  rebuild is necessary; keep SHA-1 `4996a08ee561b35a86f4cca656f4f1ca5bc274ef`.
- The correction is based on source transformations and Minecraft rendering
  conventions; confirm the visual result with a game screenshot.

## v0.25.0 — GP02A Atomic Bazooka, Barbatos Lupus Rex Ultra Large Mace, Double X Twin Satellite Cannon

Three new fully standalone, main-hand weapons. Run `/funnel give all` to distribute
all **13** equipment types, or `/funnel give atomic`, `/funnel give mace`,
`/funnel give satellite` (optional `[player]`). Command access remains limited
to OP / EmeraldREX91 / server console; item operation is allowed for others.

### GP02A アトミック・バズーカ
- Handheld dark blue long bazooka with large machined muzzle; while held, one
  enormous GP02 heat shield is rendered beside the player's left arm.
- Right-click starts a **55-tick / 2.75-second arming cycle**. On completion
  a fast glowing shell travels along the crosshair sight to the first block
  or mob within 48 blocks. The visual detonation plays rings, ascending
  smoke/cloud stem and an expanding mushroom-shaped cloud.
- Explosion does **not place TNT, break terrain, light fires or spawn physical
  explosive entities**. Radius 7 blocks with distance falloff, line-of-sight
  screening, once-only server-side damage, knockback, and 600-tick cooldown.
- Switching weapons or changing worlds cancels charging and removes the shield.

### ASW-G-08 超大型メイス
- Long two-handed styled shaft and thick gray, armored spiked hammer head.
- Left-click entity deals heavy contact damage (11 default) with knockback
  and hit debounce; right-click triggers a 4-block radius heavy ground
  impact shockwave, particles, knockback and up to 9 base damage (110-tick CD).
- No block modification; no separate client mod.

### GX-9901-DX ツインサテライトキャノン
- Handheld activation controller; six individually modeled gold reflector
  panels follow the wearer's back, plus two independent long shoulder cannons.
- Left-click OR sneak-right-click deploys/folds the six reflective panels
  and moves the two cannons into firing position over 22 ticks.
- Normal right-click after deployment starts a 75-tick energy charge.
  On completion two real cannon-origin beams aim at the player's crosshair,
  with block occlusion, ray-traced mob hits, damage aggregated per target,
  a repeated white/blue beam core and golden particle glints.
- Cooldown 360 ticks. Charge is cancelled by disconnecting, dying,
  changing the held weapon or switching worlds.

### Model and system integration
- Six complete editable Blockbench source files and matching JSON item models:
  `gp02_atomic_bazooka`, `gp02_atomic_shield`,
  `barbatos_ultra_mace`, `gx_twin_satellite_controller`,
  `gx_satellite_reflector`, `gx_satellite_barrel`.
- Models use existing `funnel:item/brau_bro_cannon` material swatches in the
  bundle; unique PDC keys prevent any old equipment from being misrecognized.
  Draws only the equipment of the held weapon; ghost ItemDisplays are removed
  on switch, death, logout, world transfer and plugin disable.
- Dedicated settings under `heavy-weapons.atomic`, `.mace`, `.satellite`.
  New `/funnel atomic status`, `/funnel mace status`,
  `/funnel satellite status` report held weapon/cooldowns.
- Visuals and damage logic are **server-side**, tested for static correctness
  and build validity; do not consider the in-game pose finalized without F5
  screenshots and weapon hits under actual server conditions.


## v0.26.0 — Gundam weapon model-fidelity and mechanical refinement

**GP02A / Atomic Bazooka.** Comparing kit references reveals the rear barrel
stowage and huge white *radiator shield* are as important as the long dark-blue
bazooka itself. Updated the editable shield model to a tall stepped hexagonal
outline with white armor plating, red winged warning emblem, yellow vent/shutter
rows, steel back-side stored bazooka-barrel clamps, carrying handle and locks.
The bazooka now has finer dark-metal receiver bands, red/gold safety markings,
side optical sensor, eight raised heat rails, and a properly reinforced muzzle.
The held model remains a complete firearm; the shield stowage is a **decorative
mechanical detail**, not yet an independent detachable muzzle assembly. Larger
left-side shield (scale 0.85) and muzzle-origin launch effects. Nuclear flash,
shock rings and mushroom clouds stay **cosmetic with no terrain destruction**.

**Lupus Rex / Super Large Mace.** Refined the head toward the real long,
flat, spiked gunmetal spear silhouette instead of an undifferentiated gray
hammer cube. Added longitudinal segmented armor, side cutting claws,
metallic reinforced head, telescoping center column, rear butt spike and an
individually modeled **front pile bunker**. Sneak + right-click triggers
an animated active-pile variant, followed by a block-occluded precise stab at
4.5 blocks (default 17 damage, 165-tick cooldown). Normal right-click is
still the area slam. The item always returns to its normal model, even if the
player switches slots, quits, dies or the plugin stops. New source model and
item asset: `barbatos_ultra_mace_pile` (not a separate give-all item).

**Double X / Twin Satellite Cannon.** Replaced simplified square gold panels
with independently detailed gold/ivory, tapered radiator petals, navy and
silver hinges, metallic frame and numerous gold capture cells. Six separately
posed panels fold flat to the back and, when toggled, spread into a **three-petal
upper/middle/lower fan on each side**, including independent rotations around
Z and X rather than only changing their entity positions. Rebuilt the white
+ cobalt shoulder cannon shells, silver long barrel rails, green muzzle and
power indicators. Barrel pitch is now driven by the controller's look pitch.
The firing rays now begin at the barrel's actual forward end, about 1.1 blocks
from the cannon display center, and the panels glow gold while charging.

**Common technical detail.** The six source BBModels and matching packed model
JSON use a new dedicated **64×64 heavy_weapon_palette** with white, navy,
steel, bronze, red, orange, cyan and violet swatches. The atlas is a real PNG
in the pack, never a missing inherited Brau-Bro material. Cuboid geometry and
UV maps remain identical between each editable source and game export.
The existing `/funnel give atomic|mace|satellite|all`, OP/EmeraldREX91
restrictions, safe block occlusion, server-side particle combat and all
other weapons are preserved. Automated tests verify the source-to-pack UV
relationship, detailed model parts, pile state and stage transitions.

**Caveat:** Model and behavior refinements are validated by source checks and
Gradle CI, not by an in-game side-by-side reference screenshot; hand pose,
barrel aiming and 3rd-person alignment may still require tuning.

## EmeraldMain 連携（Paper）

初回は従来どおり plugins にこの版を1個置き、EmeraldMain と一緒に起動します。
今後は追加武器を含む main が正式版です。EmeraldMain の互換性判定のため、内部の variant は arsenal を維持します。旧通常版のホット更新テスト用 JAR からの移行時は、停止中に plugins 直下の JAR を入れ替えてください。
更新版を plugins/EmeraldMain/modules/funnelarmor.jar に置き、/ememain update funnelarmor で交換します。
搭乗中や Wiki 送信中は保留します。降車後に再実行してください。戦闘演出や一時的な状態はリセットされます。
リソースパックのクライアントへの反映は別途必要です。EmeraldMain がない環境では単体起動します。

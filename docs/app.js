// Lmg Client website: home, download, forum (threads + replies), config gallery,
// accounts and roles. All permissions are enforced by the database (row-level
// security); this file only decides what to show.
"use strict";

const SUPABASE_URL = "https://fieakrewvbyubtyxpqhr.supabase.co";
const SUPABASE_KEY = "sb_publishable__GJAqv2bWvhtt3UdGgAr2Q_NFI8TyG1"; // publishable key: meant to be public
const REPO_RAW = "https://raw.githubusercontent.com/lmgoffical/Lmg-Client/claude/modest-cray-bg98zr";
const INSTALLER_URL = REPO_RAW + "/download/Lmg-Client-Installer.zip";
const CODE_RE = /^LMG-[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{6}$/;

const sb = supabase.createClient(SUPABASE_URL, SUPABASE_KEY);
const app = document.getElementById("app");
const state = { session: null, me: null };

// ---------------------------------------------------------------------------
// helpers
// ---------------------------------------------------------------------------

function esc(s) {
  return String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}

/** Escaped text with clickable links (only http/https). */
function richText(s) {
  return esc(s).replace(/https?:\/\/[^\s<]+/g, url => {
    const clean = url.replace(/[.,!?)]+$/, "");
    const tail = url.slice(clean.length);
    return `<a href="${clean}" target="_blank" rel="noopener nofollow ugc">${clean}</a>${tail}`;
  });
}

function timeAgo(iso) {
  const s = Math.max(1, (Date.now() - new Date(iso).getTime()) / 1000);
  const units = [[31536000, "y"], [2592000, "mo"], [86400, "d"], [3600, "h"], [60, "m"]];
  for (const [n, u] of units) if (s >= n) return Math.floor(s / n) + u + " ago";
  return "just now";
}

function roleBadge(role) {
  return role && role !== "member" ? `<span class="badge ${esc(role)}">${esc(role)}</span>` : "";
}

function userLink(p) {
  if (!p) return `<span class="muted">deleted user</span>`;
  return `<a class="username ${esc(p.role)}" href="#/u/${encodeURIComponent(p.username)}">${esc(p.username)}</a>${roleBadge(p.role)}`;
}

function avatar(name) {
  let hash = 0;
  for (const ch of String(name)) hash = (hash * 31 + ch.charCodeAt(0)) | 0;
  const hue = Math.abs(hash) % 360;
  return `<div class="avatar" style="background:linear-gradient(135deg,hsl(${hue} 70% 45%),hsl(${(hue + 40) % 360} 70% 30%))">${esc(String(name)[0] || "?").toUpperCase()}</div>`;
}

function isStaff() { return !!state.me && ["owner", "admin", "moderator"].includes(state.me.role); }
function isOwner() { return !!state.me && state.me.role === "owner"; }

function normalizeCode(text) {
  let s = String(text || "").toUpperCase().replace(/[^A-Z0-9]/g, "");
  if (s.length === 9 && s.startsWith("LMG")) s = s.slice(3);
  return s.length === 6 ? "LMG-" + s : null;
}

function toast(msg) {
  const el = document.createElement("div");
  el.className = "toast";
  el.textContent = msg;
  document.body.appendChild(el);
  setTimeout(() => el.remove(), 2600);
}

async function copy(text) {
  try { await navigator.clipboard.writeText(text); toast("Copied " + text + " - paste it in Lmg Client > Configs"); }
  catch { toast("Copy this code: " + text); }
}

function friendlyError(error) {
  const m = (error && (error.message || error.error_description)) || "Something went wrong";
  if (/row-level security|permission denied/i.test(m)) return "You don't have permission to do that.";
  return m;
}

function render(html) { app.innerHTML = html; }
function setActiveNav(name) {
  document.querySelectorAll("[data-nav]").forEach(a => a.classList.toggle("active", a.dataset.nav === name));
}

// ---------------------------------------------------------------------------
// auth
// ---------------------------------------------------------------------------

async function loadMe() {
  state.me = null;
  if (!state.session) return;
  const { data } = await sb.from("profiles").select("*").eq("id", state.session.user.id).maybeSingle();
  state.me = data;
}

function renderUserbox() {
  const box = document.getElementById("userbox");
  if (state.me) {
    box.innerHTML = `
      ${isOwner() ? `<a class="btn small" href="#/admin">Owner panel</a>` : ""}
      <a href="#/u/${encodeURIComponent(state.me.username)}">${userLink(state.me).replace(/<a /, "<span ").replace(/<\/a>/, "</span>")}</a>
      <button class="btn small" id="logout">Log out</button>`;
    document.getElementById("logout").onclick = async () => { await sb.auth.signOut(); location.hash = "#/"; };
  } else {
    box.innerHTML = `<a class="btn small" href="#/login">Log in</a><a class="btn small primary" href="#/signup">Sign up</a>`;
  }
}

// ---------------------------------------------------------------------------
// pages
// ---------------------------------------------------------------------------

// Real release history, newest first (keep this updated when you release).
const CHANGELOG = [
  ["0.42.1", "<b>Cosmetics shown on you.</b> In the Cosmetics shop, every card for something you wear (hats, glasses, face, ears, neck, shoulder pets, tails, auras, back and feet) now shows your own character with your skin, instead of a default head. Armour, held items and your cape are left off the cards so they don't hide anything, and your chosen colours and glasses fit show too. Capes and wings keep their pictures. On the main menu, before you've joined a world, the pictures stay."],
  ["0.42", "<b>PvP update.</b> A new <b>Combat &gt; PvP</b> page puts every fight tool in one place. <b>Keystrokes</b>: W A S D, jump and your mouse buttons with clicks per second, lit up while held (shows the keys you've bound). <b>Item counter</b>: your totems, golden apples, pearls, wind charges, arrows, crystals and more, in neat slots; pick which in its gear, and your last one turns red. <b>Cooldowns</b>: seconds until your pearl, wind charge or knocked-down shield is ready. <b>Totem pops</b>: how many totems each player has popped since they last died, on the target info panel (or in chat if you like). <b>Toggle sprint</b> and <b>toggle sneak</b> right there, with a <b>sprint status</b> line. The <b>PvP profile</b> button swaps to a fight setup (clear view, these panels on, heavy effects off) and back. Panels you haven't moved now line up neatly instead of overlapping, and page tabs always fit across the menu."],
  ["0.41.3", "<b>Main menu crash fixed.</b> Opening Minecraft Settings from the main menu, before you'd joined a world, crashed the game (more likely right after starting, often in fullscreen). Minecraft doesn't set up its items until you first play, and the settings cards drew item icons. The same could happen on the Client tiles and the Pets screen. Until you've joined a world, those spots now show a small letter badge instead, and the real icons come back once you play."],
  ["0.41.2", "<b>Polish on the speed-ups.</b> Your own cosmetics always show in full detail, including the menu preview while using freecam. Snow at the edges of your screen no longer goes missing with a speed boost or in photo mode with a wide view. Settling snow patches keep their texture unstretched. Players wearing the same cosmetic in different colours cost less to draw."],
  ["0.41.1", "<b>Smoother again.</b> The remade cosmetics were drawing many of their pieces twice; now each piece is drawn once and looks exactly the same, so cosmetics take almost half the time they did. Players far away skip the tiny details you couldn't see anyway (zoom or photo mode still shows everything). Settling snow skips what's off the sides of your screen too, not just what's behind you. With every cosmetic and effect on, Lmg now takes about a third less of the game's time than in 0.41."],
  ["0.41", "<b>50 new cosmetics and five new kinds.</b> New tabs: <b>Face</b> (mustache, wizard beard, bandana, clown nose, pipe), <b>Neck</b> (striped scarf, bowtie, gold chain, flower lei, bell collar), <b>Back</b> (adventure pack, jetpack, guitar, twin katanas, turtle shell), <b>Shoulder</b> pets (parrot, cat, baby dragon, slime, owl) and <b>Feet</b> (sneakers, rocket boots, roller skates whose wheels spin, cowboy boots, bunny slippers). Plus Propeller Cap, Santa, Wizard, Chef, Mushroom and Samurai hats, Laser Eyes, Masquerade Mask, Ninja Band, Unicorn Horn, Wolf and Mouse Ears, Peacock Fan, Mermaid Fin, Bee, Void and Leaf Wings, Snowfall, Music Notes, Bubbles and Storm auras, and four moving capes: Snowy Village, Equalizer, Lava Lamp and Fireworks. Glowing and see-through parts now show from every side."],
  ["0.40", "<b>Your feedback, fixed.</b> Includes the 0.39 remake of every cosmetic. Tails start just outside your cape instead of hiding under it. New Glasses height and Glasses distance sliders (You &gt; Outfit) line glasses up with your skin's eyes, and other Lmg players see it too. Motion blur pauses while you zoom and no longer leaves ghostly smears on fast changes. Cosmetics are easier to find: press K, use the new Cosmetics button in the pause menu, or the highlighted button on the Right Shift home. The empty Pets screen no longer overlaps itself."],
  ["0.39", "<b>Every cosmetic, remade.</b> All 47 3D cosmetics are rebuilt from scratch with more detail and better movement: proper crowns and cowboy hats, feathered angel wings, bat-wing demons and dragons, fluffy tails, blinking frog eyes and a lot more. Plus 12 new ones: Viking Helmet, Astronaut Helmet, Pirate Tricorn, Phoenix Wings, Mech Wings, Orbiting Blades, Rune Circle, Kitsune Tails, Scorpion Tail, Antlers, Axolotl Gills and a Holo HUD. And five new moving capes: Thunderstorm, Code Rain, Hyperspace, Koi Pond and Phoenix."],
  ["0.38.1", "<b>Smoother.</b> With everything switched on, Lmg now uses about a third less of the game's time: cosmetics work out their lighting once instead of every frame, settling snow skips what's behind you, animated capes only update when someone can see them, the fairy wings are half as heavy with the same look, and the minimap stops re-mapping land it mapped a moment ago."],
  ["0.38", "<b>Play with friends (Essential).</b> The app now installs Essential too, so you can host your single-player world and invite friends, or join theirs, without a server. The title screen has a Play with friends button that opens Essential's friends list, and the pause menu has Essential's invite button. Essential asks you to accept its own terms the first time. Don't want it? Switch it off in the app's Mods tab and it stays off, even when it updates. App 1.3.2."],
  ["0.37.1", "<b>Share codes stay yours.</b> Config codes and uploaded configs no longer carry your personal settings (your UID, friend nicknames, friends and sharing switches, menu position, crash-report choice). Old codes still work."],
  ["0.37", "<b>Crash reports.</b> If the game crashes, the next time it starts it asks if you'd like to send the crash report so it gets fixed: Send, Always send, or Don't send. Your name, account ID, folder names and IP are taken out first. Change it any time in Menu &gt; Help &gt; Crash reports. The app (1.3.1) has a <b>Just update</b> button next to Play, for updating without starting the game."],
  ["0.36.2", "<b>Skeet menu drags properly.</b> Moving the menu by its top bar in the Skeet style now takes the grey group boxes along with everything else (they used to stay behind). The \"Accent on Skeet/Neverlose\" switch is now called \"Use my accent\" so it fits in its box."],
  ["0.36.1", "<b>Capes that move.</b> Every Lmg cape is animated now: the aurora ripples, the galaxy turns, flames flicker and embers rise, petals fall, waves roll, fireflies blink, the synthwave grid scrolls, clouds drift and the racing flag moves. Other Lmg players see yours move too. Don't want it? You &gt; Outfit &gt; Animated capes. The 1.8.9 edition (1.0.1) gets moving capes as well."],
  ["0.36", "<b>A new home for the menu.</b> Right Shift now opens big tiles: Cosmetics, Pets, Friends and Edit HUD up top, then one tile for each group, plus Search and Minecraft settings. Click a tile to open that group; Back takes you to the tiles again. Like the old sidebar better? Menu &gt; Look &gt; Menu home &gt; Sidebar, or the Sidebar menu button top right."],
  ["0.35.5", "<b>Zoom your way.</b> Game &gt; Tools now has a Zoom amount slider (1.5x to 30x closer) and a Zoom speed slider (1 very slow to 10 very fast). It starts on 3, slower than before, so it glides in instead of jumping. Scrolling while zooming still takes you further, on top of your amount."],
  ["0.35.4", "<b>Left clicks fixed everywhere.</b> Minecraft 26.3 numbers mouse buttons differently, and Lmg was still using the old numbers. That's why the Cosmetics tabs and items ignored left clicks. It also broke a few other things: a left click stepped settings backwards, erased in the crosshair editor, reset held-item sliders and HUD panels, and did the wrong thing on the world map. Clicking your character in the Right Shift menu opens Cosmetics again, and the CPS counter counts left and right clicks correctly."],
  ["0.35.3", "<b>Small fixes.</b> Your own UID now updates if it changes on the server (it used to stay as the first number you got). The Cosmetics screen writes a line to the game log for each click, to help track down clicks that don't seem to do anything."],
  ["0.35.2", "<b>\"Before you start\" fixed.</b> The Got it and Privacy policy buttons no longer sit on top of the text: the card now fits its text, the buttons have proper boxes, and on small windows the text scrolls while the buttons stay put."],
  ["0.35.1", "<b>Cosmetics clicks fixed.</b> The tabs down the side and the + buttons now react to exactly where they're drawn. And if you were matching your partner's outfit, picking something yourself now stops matching (it used to put their outfit back on you every couple of seconds, so it looked like the buttons did nothing). Turn matching back on with the button at the top."],
  ["0.35", "<b>34 new cosmetics and a new Tails tab.</b> Tails: cat, fox, bunny, devil, dragon and robot, and they swish as you walk. Hats: witch, cowboy, party, flower crown, frog, headphones and a star crown. Glasses: heart, round, star, snow goggles and a monocle. Ears: bear, devil horns, bug antennae and elf. Wings: fairy, dragon and crystal. Auras: heart orbit, planet rings, leaf swirl and spirit flames. Capes: Moonlit Sea, Inferno, Rainbow, Night Forest and Racer. Shared tails show for other Lmg players too."],
  ["0.34", "<b>Pets climb on you.</b> One setting: You &gt; Outfit &gt; Pets climb on me. Your pets on Follow hop up onto your head and shoulders one after another, sit there a while, then hop down and walk about. Players climbing on each other is gone: the Climbing page, its key and the asking are all removed, and so is everything the server kept for it."],
  ["0.33", "<b>No more asking - and pets play too.</b> Climbing is a setting now: Social &gt; Climbing &gt; Who can climb on me (nobody, your partner, friends or everyone). Pets can be set to Play around me, and pets on Follow come and play when you stand still: hopping round you, bouncing, nuzzling up, then sitting beside you."],
  ["0.32", "<b>Climb on anyone (who says yes).</b> You don't need to be friends or partners any more: look at someone with Lmg and climb - they get a little card asking, and press Y (yes for 2 hours), U (always) or N (no). See who can climb on you, clear it, or stop people asking, in Social &gt; Climbing."],
  ["0.31", "<b>Partners, closer.</b> If your partner says yes (Social &gt; Partner &gt; Let my partner climb on me), you can sit on their head or their shoulder. Stand still next to them for a bit and you start playing around them: hopping round, pulling their arm, poking them, then sitting down together. Other Lmg players see it too."],
  ["0.30", "<b>Delete means delete.</b> Menu &gt; Help &gt; Delete all my Lmg data wipes everything our server has about you: friends, invites, your UID, shared pets and cosmetics, and the config codes you shared. On the website, your profile page has Delete my account, which removes your login, profile and every post."],
  ["0.29", "<b>Easier, and more of everything.</b> Search every setting (or just start typing), a gear for more options, starting looks (Clean, Showcase, PvP, Cosy), profiles you swap with a key, and one-click low-end mode. New: PvP stats (CPS, combo, reach), an armour panel, hit sounds, hotbar styles, coloured inventories, name tag styles, damage number styles, four new skies, autumn leaves, ground mist, film grain and lens effects. Photo mode gets a self-timer, poses, a grid, ready-made looks and depth of field. Invite friends to your server, and give them nicknames."],
  ["0.28", "<b>Your sword, your crosshair.</b> Move, turn and resize what you hold and watch it change as you drag (try Big &amp; low). Draw your own crosshair pixel by pixel, use the Lmg star, and make it spin. The tour now asks first, with a clear No thanks."],
  ["0.27", "<b>Easier to find your way.</b> The menu is now seven groups with pages (Visuals has Sky, Weather, Effects and Cinematic), and a short tour shows you round the first time. Pick any colour with a slider instead of presets. New: your own crosshair, damage numbers, hurt flash colour, motion blur and colour filters. Lmg UIDs (low numbers are rare), and snow that doesn't look like tiles."],
  ["0.26", "<b>Friends &amp; more.</b> Friends list with one-click join, partners with matching outfits, an emote wheel (G), photo mode (F8), snow that settles around you, a way back to where you died, and seasonal menus."],
  ["0.25", "<b>Snow.</b> Right Shift now greys out the world behind the menu, and snow falls around it and piles up on top."],
  ["0.24", "<b>The app.</b> Lmg has its own little app now. Press Play and it updates everything, then opens Minecraft for you."],
  ["0.23", "<b>Smoother.</b> A new FPS tab, and the trail, ore glow and minimap do a lot less work."],
  ["0.22", "<b>Cinematic.</b> Golden-hour shaders in one click, a film mode on F7, and a proper colour picker."],
  ["0.21", "<b>See each other\'s pets.</b> Turn on sharing and other Lmg players can see your pets and cosmetics."],
  ["0.20", "<b>Pets.</b> 25 animals or a tiny version of anyone. Name them, put them on your shoulder."],
  ["0.19", "<b>Safer by default.</b> Freecam and ore glow stay off on servers. Real terms and privacy pages."],
  ["0.18", "<b>Maps and keys.</b> Minimap, world map, waypoints, zoom, freecam, and you can rebind everything."],
  ["0.17", "<b>Cosmetics menu.</b> 24 things to wear, each in any colour, plus your own skins and Blockbench models."],
  ["0.16", "<b>Better cosmetics.</b> Wings bend and fold when they flap, a real 3D halo, crown and cat ears, and a nicer China hat."],
  ["0.15", "<b>Website + forum.</b> Accounts, threads, a config gallery, and a link to it from the in-game Configs menu."],
  ["0.14", "<b>Short config codes.</b> Share a setup as <code>LMG-ABC234</code> instead of a wall of text."],
  ["0.13", "<b>Saved configs.</b> Save as many setups as you want and swap between them."],
  ["0.12", "Skeet and Neverlose styles redone after comparing them with reference screenshots."],
  ["0.10", "<b>Menu styles.</b> The Lmg menu can now look like Skeet or Neverlose."],
  ["0.9", "Smaller, cleaner menu. Drag your HUD anywhere."],
  ["0.8", "Smaller held items for PvP, and a Star of David totem."],
  ["0.7", "Glowing outline on whatever you're aiming at, plus their health and gear."],
  ["0.6", "Block overlay, aurora in the night sky, kill effects, fullbright."],
  ["0.5", "Wings, halo, crown, cat ears and the Lmg cape."],
];

const FAQ = [
  ["Is this a hack client?", "No. Everything is visual and client-side: skies, cosmetics, HUD, menus. There's no aim assist, reach or anything that plays the game for you."],
  ["Will I get banned for using it?", "Nobody can promise that for any mod, so please read each server's rules. Lmg turns on server-safe mode by default: on multiplayer servers it keeps freecam and ore glow off. Ore edges is a texture pack, so switch it off on servers that don't allow it."],
  ["Is it free?", "Yes. It's free to download and use, it isn't for sale, and there are no ads. See the Licences page for the details."],
  ["Who makes it?", "A small independent team. Lmg Client is not made by, connected to or endorsed by Mojang AB or Microsoft. Minecraft is a trademark of Mojang AB."],
  ["Can other people see my wings, cape or pets?", "Other Lmg players can, if you switch on Share pets & cosmetics (in the Pets screen, or Game &gt; Tools). It's off until you turn it on. People without Lmg just see your normal skin."],
  ["Which version of Minecraft?", "Java Edition 26.3 with Fabric. The installer sets everything up for you."],
  ["What's a UID?", "Your Lmg number. Press Get mine in Social &gt; UID (or turn on Friends) and you get the next one, for good. The lower it is, the rarer: 1 to 10 are Founders, up to 100 OG, up to 1000 Early. Other Lmg players see it on your name tag."],
  ["Where did a setting go?", "Click Search at the top of the menu (or just start typing) and type its name. Settings are grouped into Visuals, You, Combat, HUD, Social, Menu and Game. Menu &gt; Help &gt; Show me around runs the tour again."],
  ["My game is slow. What should I turn off?", "Game &gt; FPS &gt; Low-end mode turns the heavy things down in one click, and puts them back when you turn it off. The little bars next to a setting show how much it costs."],
  ["What do my friends see?", "If you turn on Friends: that you're online, what you're doing, and the server you're on (unless you switch Show my server off). Nobody else sees any of it, and turning Friends off deletes it."],
];

async function pageHome() {
  setActiveNav("home");
  render(`
    <section class="hero">
      <div>
        <div class="meta-line" id="meta-line">free &middot; java edition &middot; fabric</div>
        <h1>Minecraft, but it looks <span class="squiggle">how you want.<svg viewBox="0 0 200 14" preserveAspectRatio="none" aria-hidden="true"><path d="M2 9 C 30 2, 55 13, 85 7 S 140 2, 170 8 S 192 10, 198 5" fill="none" stroke="#f2c14e" stroke-width="3" stroke-linecap="round"/></svg></span></h1>
        <p>I got bored of every client looking the same, so I made my own. Change the sky, put wings on your back, restyle the whole menu &mdash; then send your setup to a friend with one short code.</p>
        <div class="actions">
          <a class="btn primary" href="#/download">Download for Windows</a>
          <a href="#/configs">or browse people's configs &rarr;</a>
        </div>
        <div class="stat-line" id="stat-line"></div>
      </div>
      <div class="shot photo">
        <img src="img/outfits.jpg" alt="Four Minecraft characters wearing Lmg cosmetics: angel wings with a crown, neon wings with a visor, demon wings with a top hat, and butterfly wings with fox ears" width="1260" height="390">
        <span class="caption">four outfits, all made in the cosmetics menu</span>
        <div class="sticker">it's free</div>
      </div>
    </section>

    <section class="section" id="announce-section" hidden>
      <div class="section-head"><h2>News</h2><a class="small" href="#/c/announcements">all announcements</a></div>
      <div class="card list" id="announcements"></div>
    </section>

    <section class="section">
      <div class="section-head"><h2>What you can change</h2><span class="label">press right shift in game</span></div>
      <div class="does">
        <div><h3>The sky</h3><p>Sunset, inferno, midnight or a void. Pin the time to night, kill the fog, add an aurora.</p></div>
        <div><h3>Your character</h3><p>Over 50 capes, wings, hats, glasses, ears, tails and auras, each in any colour. Or bring your own skin and Blockbench models.</p></div>
        <div><h3>Pets</h3><p>A cat on your shoulder, a fox at your heels, or a tiny version of your friend. Name them whatever you want.</p></div>
        <div><h3>PvP stuff</h3><p>A glow on whoever's close, a different colour once you can actually hit them, and smaller swords.</p></div>
        <div><h3>Maps and keys</h3><p>A minimap, a world map with waypoints, zoom with your own amount and speed, freecam, and every key can be changed.</p></div>
        <div><h3>Cinematic</h3><p>Golden-hour shaders in one click and a film mode with black bars, for when you're recording.</p></div>
        <div><h3>The menu itself</h3><p>Keep the Lmg look or switch it to a Skeet or Neverlose style. Same settings, different look.</p></div>
        <div><h3>Sharing</h3><p>Save a setup and send it as <code>LMG-ABC234</code>. Your friend types it in and has your look.</p></div>
        <div><h3>Friends</h3><p>See who's on and which server they're playing, and join them with one click. Pick a partner to match outfits.</p></div>
        <div><h3>Pets climb on you</h3><p>Turn it on and your pets hop up onto your head and shoulders now and then, sit a while, and hop back down.</p></div>
        <div><h3>Emotes</h3><p>Hold G for the wheel: wave, hug, sit, dance and more. Other Lmg players on your server see them too.</p></div>
        <div><h3>Photo mode</h3><p>F8 freezes the world. Fly the camera, add a filter and a Polaroid frame, and save the shot.</p></div>
        <div><h3>Winter</h3><p>Snow that falls and settles on the ground around you - only on your screen, so it's fine anywhere.</p></div>
        <div><h3>Any colour you like</h3><p>Sky, aurora, trails, hits, crosshair, menu background, cosmetics: drag a slider to pick the exact shade.</p></div>
        <div><h3>Crosshair &amp; effects</h3><p>Pick a crosshair, draw your own pixel by pixel or use the Lmg star, and make it spin. Plus damage numbers, a hurt flash in any colour, motion blur and colour filters.</p></div>
        <div><h3>Find anything</h3><p>Search every setting, or just start typing. The little gear next to a setting opens its finer options.</p></div>
        <div><h3>PvP panels</h3><p>Clicks per second, combo and reach (real hits only), plus your armour with how worn it is. Hit sounds too.</p></div>
        <div><h3>Looks &amp; profiles</h3><p>Start from Clean, Showcase, PvP or Cosy. Keep an Everyday, PvP and Screenshots setup and swap with one key.</p></div>
        <div><h3>Held items</h3><p>Move, turn and resize your sword with sliders and watch it change in your hand. Big &amp; low is the showcase look.</p></div>
        <div><h3>UIDs</h3><p>Grab your Lmg number. The lower it is, the rarer: Founders get 1 to 10. It shows on your name tag for other Lmg players.</p></div>
      </div>
    </section>

    <section class="section">
      <div class="section-head"><h2>Straight from the game</h2><span class="label">real screenshots, nothing touched up</span></div>
      <div class="gallery">
        ${[
          ["newcos", "New in 0.35: tails, a witch hat, dragon wings, frog hat and more", "Eight players in different new outfits: a witch hat with fairy wings, devil horns with dragon wings and a fire cape, a frog hat with round glasses, headphones with goggles and crystal wings, a party hat with heart shades, a cowboy hat with a racing cape, a flower crown with fairy wings, and a star crown with star shades"],
          ["tails", "The new Tails tab: cat, fox, bunny, devil, dragon and robot", "The Cosmetics menu on the Tails tab, with a fox tail picked and its colour sliders"],
          ["legacy189", "New: the 1.8.9 PvP edition, with HUD, zoom, crosshair and capes", "Four Minecraft 1.8.9 screens: the Lmg title screen, the Lmg menu tiles, the HUD with keystrokes and armour, and a player from behind wearing a cherry blossom cape and a halo"],
          ["photo", "Photo mode (F8): a warm filter and a Polaroid frame", "A Polaroid-framed photo of a player waving in a cherry grove by a pond"],
          ["partner", "Partners match outfits, each in their own colour", "Two players from behind wearing the same butterfly wings, one pink and one blue, with a heart on one name tag"],
          ["wheel", "Hold G for emotes. The middle shows you doing it", "The emote wheel: eight emotes around a preview of the player dancing"],
          ["friends", "Friends, with a Join button when they're on a server", "The Friends screen listing a request, two friends online and some offline"],
          ["winter", "Winter: snow falls and settles, only on your screen", "Snow falling on a field that is starting to turn white, with cherry trees behind"],
          ["menu", "Right Shift: the world goes black and white behind the menu", "The settings menu with snow settling on its top edge over a grey world"],
          ["death", "After dying: a trail and a beam back to the spot", "A trail of small red sparkles leading across a field at night to a red beam"],
          ["emotes", "Other Lmg players see your emotes too", "Two players dancing side by side"],
          ["petsclimb", "Pets climb on you: a cat on your head, a fox and a parrot on your shoulders", "A player in a field with a black cat sitting on their head, a fox on one shoulder and a red parrot on the other"],
          ["pvp", "PvP stats, armour, hotbar style and a name tag in your colour", "A zombie labelled Training dummy with a pink name box, a damage number, and panels for clicks per second, combo, reach and armour"],
          ["more", "A gear next to a setting opens more options", "The crosshair options card: size, spin, gap, line length, thickness, centre dot and dark edge"],
          ["held", "Big &amp; low: your sword held low and to the middle", "A first-person view holding a big diamond sword low in the middle of the screen, angled up to the right"],
          ["crosshair", "Draw your own crosshair, with previews on sky, grass and cave", "The crosshair editor: a pink plus drawn on a pixel grid, three small previews and options for mirror, spin and colour"],
          ["groups", "Seven groups, with pages along the top", "The settings menu on Visuals, Effects, listing crosshair, damage number and motion blur options"],
          ["effects", "Your own crosshair turns red in reach, and damage numbers pop up", "A zombie in a cherry grove with a small damage number above its head and a red crosshair on it"],
        ].map(([img, cap, alt]) => `<figure><a href="img/shots/${img}.jpg" target="_blank" rel="noopener"><img src="img/shots/${img}.jpg" alt="${alt}" loading="lazy" width="1280" height="720"></a><figcaption>${cap}</figcaption></figure>`).join("")}
      </div>
    </section>

    <section class="section grid two">
      <div>
        <div class="section-head"><h2>Recent updates</h2><a class="small" href="#/changelog">everything so far</a></div>
        <ul class="changelog">${CHANGELOG.slice(0, 6).map(([v, what]) => `<li><span class="v">v${v}</span><span class="what">${what}</span></li>`).join("")}</ul>
      </div>
      <div>
        <div class="section-head"><h2>Questions</h2></div>
        ${FAQ.map(([q, a]) => `<details><summary>${esc(q)}</summary><p>${esc(a)}</p></details>`).join("")}
      </div>
    </section>`);

  sb.rpc("site_stats").then(({ data }) => {
    const s = data || {};
    const parts = [];
    if (s.members > 0) parts.push(`${s.members} ${s.members === 1 ? "person has" : "people have"} joined`);
    if (s.configs > 0) parts.push(`${s.configs} configs shared`);
    const el = document.getElementById("stat-line");
    if (el) el.textContent = parts.join(" · ");
  });
  fetch(REPO_RAW + "/download/manifest.json", { cache: "no-store" }).then(r => r.json()).then(m => {
    const el = document.getElementById("meta-line");
    if (el) el.innerHTML = `v${esc(m.version)} &middot; free &middot; minecraft ${esc(m.minecraft)} &middot; fabric`;
  }).catch(() => {});

  const { data } = await sb.from("threads")
    .select("id,title,created_at,pinned,locked,config_code,reply_count,author:profiles(username,role)")
    .eq("category_id", "announcements").order("pinned", { ascending: false }).order("created_at", { ascending: false }).limit(3);
  if (data && data.length && document.getElementById("announcements")) {
    document.getElementById("announcements").innerHTML = data.map(threadRow).join("");
    document.getElementById("announce-section").hidden = false;
  }
}

async function pageDownload() {
  setActiveNav("download");
  render(`
    <div class="grid two">
      <div>
        <div class="label" id="version">java edition</div>
        <h1 style="margin-top:8px">Get Lmg Client</h1>
        <p class="muted">A small app (under 1 MB). It installs Fabric, Lmg Client, Sodium, Lithium, Iris and Essential (for playing with friends), keeps all of them - and itself - up to date, and opens the Minecraft Launcher with Lmg picked. You still sign in with the normal Minecraft Launcher; the app never sees your password. Your normal Minecraft isn't touched.</p>
        <a class="btn primary" href="${INSTALLER_URL}">Download the app</a>
        <p class="muted small" style="margin-top:14px">Windows may say "Windows protected your PC" because the app isn't signed yet &mdash; click <i>More info &rarr; Run anyway</i>.</p>
        <details class="small" style="margin-top:10px"><summary>Check the file</summary><p class="muted small">Its SHA-256 is <code>7f6f773f675bd8105670ed610f21264863f8b0a31447bfaadfa63447e16c5678</code> (run <code>Get-FileHash Lmg-Client-Installer.zip</code> in PowerShell). Prefer the old way? <a href="https://github.com/lmgoffical/Lmg-Client/raw/claude/modest-cray-bg98zr/installer/Install-Lmg-Client.bat">Install-Lmg-Client.bat</a> still works.</p></details>
        <img class="app-shot" src="img/app.png" alt="The Lmg Client app: a greeting with your skin, a Play button and the changelog" width="940" height="580">
      </div>
      <div class="card">
        <h3>Installing</h3>
        <ol class="muted" style="padding-left:20px;margin:0">
          <li>Open the Minecraft Launcher once and sign in, then close it.</li>
          <li>Open the zip and double-click <b>Lmg Client.exe</b>. It adds itself to your Desktop and Start menu.</li>
          <li>Press <b>Play</b>. The first time it installs everything (about a minute).</li>
          <li>The Minecraft Launcher opens with <b>Lmg Client</b> picked: press Play there.</li>
          <li>In game, press <b>Right Shift</b>.</li>
        </ol>
        <p class="muted small" style="margin-bottom:0">Updates happen by themselves: just open the app and press Play.</p>
      </div>
    </div>

    <section class="section">
      <div class="section-head"><h2>Other versions</h2><span class="label">for players on older minecraft</span></div>
      <div class="grid two">
        <div class="card">
          <div class="label" id="v189">minecraft 1.8.9 · forge</div>
          <h3 style="margin-top:8px">1.8.9 PvP edition</h3>
          <p class="muted">A smaller Lmg Client for 1.8.9: the Right Shift menu, a HUD you can drag around (FPS, CPS, keystrokes, armour, potions, coordinates, ping, clock), zoom with your own amount and speed, a custom crosshair, toggle sprint, fullbright, the Lmg capes, a halo, China hat and cat ears, and the Lmg title screen. Visual only, nothing that plays for you.</p>
          <a class="btn primary" id="dl189" href="${REPO_RAW}/download/lmg-client-1.8.9-1.0.1.jar">Download for 1.8.9</a>
          <p class="muted small" style="margin-top:12px">Friends, emotes and pets are only in the main version. On 1.8.9, only you see your cape and cosmetics.</p>
        </div>
        <div class="card">
          <h3>Installing on 1.8.9</h3>
          <ol class="muted" style="padding-left:20px;margin:0">
            <li>Install <b>Forge for 1.8.9</b> from <a href="https://files.minecraftforge.net/net/minecraftforge/forge/index_1.8.9.html" target="_blank" rel="noopener">files.minecraftforge.net</a> (11.15.1.2318 is the usual one). Run the installer and pick <i>Install client</i>.</li>
            <li>Put the Lmg jar in your mods folder: press Win+R, type <code>%appdata%\\.minecraft\\mods</code>, press Enter, and drop the file in.</li>
            <li>In the Minecraft Launcher, pick the <b>forge 1.8.9</b> install and press Play.</li>
            <li>In game, press <b>Right Shift</b>. Hold <b>C</b> to zoom.</li>
          </ol>
          <p class="muted small" style="margin-bottom:0">It works next to OptiFine and other 1.8.9 Forge mods.</p>
        </div>
      </div>
    </section>`);
  try {
    const m = await (await fetch(REPO_RAW + "/download/manifest.json", { cache: "no-store" })).json();
    document.getElementById("version").textContent = `v${m.version} · minecraft ${m.minecraft}`;
    const ed = (m.editions || []).find(e => e.minecraft === "1.8.9");
    if (ed) {
      document.getElementById("v189").textContent = `v${ed.version} · minecraft 1.8.9 · forge`;
      document.getElementById("dl189").href = `${REPO_RAW}/download/${ed.file}`;
    }
  } catch { /* keep the default label */ }
}

// little hand-drawn style icons for the forum categories
const CAT_ICONS = {
  announcements: `<svg viewBox="0 0 24 24" fill="none" stroke="#f2c14e" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 11v2a1 1 0 0 0 1 1h2l5 4V6L6 10H4a1 1 0 0 0-1 1z"/><path d="M15.5 8.5a5 5 0 0 1 0 7"/><path d="M18.5 5.5a9 9 0 0 1 0 13"/></svg>`,
  configs: `<svg viewBox="0 0 24 24" fill="none" stroke="#3d9bff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12M20 18h0"/><circle cx="16" cy="6" r="2"/><circle cx="10" cy="12" r="2"/><circle cx="18" cy="18" r="2"/></svg>`,
  general: `<svg viewBox="0 0 24 24" fill="none" stroke="#a3b0c4" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12a8 8 0 0 1-11.6 7.1L4 20l1-4.6A8 8 0 1 1 21 12z"/></svg>`,
  support: `<svg viewBox="0 0 24 24" fill="none" stroke="#4fd49a" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><path d="M9.5 9a2.5 2.5 0 1 1 3.5 2.3c-.6.3-1 .9-1 1.5V14"/><path d="M12 17.5h0"/></svg>`,
  suggestions: `<svg viewBox="0 0 24 24" fill="none" stroke="#ff8fa3" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 18h6M10 21h4"/><path d="M12 3a6 6 0 0 0-3.5 10.9c.6.4 1 1.1 1 1.8V16h5v-.3c0-.7.4-1.4 1-1.8A6 6 0 0 0 12 3z"/></svg>`,
};

async function pageForum() {
  setActiveNav("forum");
  render(`<div class="section-head" style="margin-top:0"><h1 style="margin:0">Forum</h1><span class="muted small">Be decent. Staff can lock or remove anything that isn't.</span></div><div class="card list" id="cats"><div class="empty">Loading...</div></div>`);
  const [{ data: cats }, { data: recent }] = await Promise.all([
    sb.from("categories").select("*").order("sort"),
    sb.from("threads").select("id,title,category_id,last_activity").order("last_activity", { ascending: false }).limit(60),
  ]);
  const counts = await Promise.all((cats || []).map(c =>
    sb.from("threads").select("id", { count: "exact", head: true }).eq("category_id", c.id).then(r => r.count || 0)));
  const latest = {};
  for (const t of recent || []) if (!latest[t.category_id]) latest[t.category_id] = t;
  document.getElementById("cats").innerHTML = (cats || []).map((c, i) => `
    <a class="cat-row" href="#/c/${esc(c.id)}">
      <div class="cat-icon">${CAT_ICONS[c.id] || CAT_ICONS.general}</div>
      <div class="grow">
        <div class="title-line">${esc(c.name)} ${c.staff_only ? `<span class="tag pinned">staff</span>` : ""}</div>
        <div class="meta">${esc(c.description)}</div>
      </div>
      <div class="count">${counts[i]} threads<br>${latest[c.id] ? esc(timeAgo(latest[c.id].last_activity)) : ""}</div>
    </a>`).join("");
}

function threadRow(t) {
  return `
    <a class="thread-row" href="#/t/${t.id}">
      ${avatar(t.author ? t.author.username : "?")}
      <div class="grow">
        <div class="title-line">${t.pinned ? `<span class="tag pinned">pinned</span>` : ""}${t.locked ? `<span class="tag locked">locked</span>` : ""}${t.config_code ? `<span class="tag config">config</span>` : ""}${esc(t.title)}</div>
        <div class="meta">by ${t.author ? esc(t.author.username) : "deleted user"}${t.author ? roleBadge(t.author.role) : ""} &middot; ${esc(timeAgo(t.created_at))}</div>
      </div>
      <div class="count">${t.reply_count ?? 0} replies</div>
    </a>`;
}

async function pageCategory(id) {
  setActiveNav("forum");
  const { data: cat } = await sb.from("categories").select("*").eq("id", id).maybeSingle();
  if (!cat) return render(`<div class="empty">That category doesn't exist.</div>`);
  const canPost = state.me && (!cat.staff_only || isStaff());
  render(`
    <div class="row between"><div><a class="muted small" href="#/forum">&larr; Forum</a><h1>${esc(cat.name)}</h1><div class="muted">${esc(cat.description)}</div></div>
    ${canPost ? `<a class="btn primary" href="#/new/${esc(cat.id)}">New thread</a>` : state.me ? "" : `<a class="btn" href="#/login">Log in to post</a>`}</div>
    <div class="card list" style="margin-top:16px" id="threads"><div class="empty">Loading...</div></div>`);
  const { data, error } = await sb.from("threads")
    .select("id,title,pinned,locked,config_code,reply_count,created_at,last_activity,author:profiles(username,role)")
    .eq("category_id", id).order("pinned", { ascending: false }).order("last_activity", { ascending: false }).limit(100);
  document.getElementById("threads").innerHTML = error ? `<div class="empty">${esc(friendlyError(error))}</div>`
    : data.length ? data.map(threadRow).join("") : `<div class="empty">Quiet in here. Start something?</div>`;
}

async function pageThread(id) {
  setActiveNav("forum");
  const { data: t, error } = await sb.from("threads")
    .select("*, author:profiles(username,role,created_at), category:categories(id,name)")
    .eq("id", id).maybeSingle();
  if (error || !t) return render(`<div class="empty">That thread doesn't exist (or was deleted).</div>`);
  const { data: posts } = await sb.from("posts").select("*, author:profiles(username,role)").eq("thread_id", id).order("created_at");
  const mine = state.me && t.author_id === state.me.id;
  const canReply = state.me && (!t.locked || isStaff());

  render(`
    <a class="muted small" href="#/c/${esc(t.category.id)}">&larr; ${esc(t.category.name)}</a>
    <h1 style="margin-top:6px">${t.pinned ? `<span class="tag pinned">pinned</span>` : ""}${t.locked ? `<span class="tag locked">locked</span>` : ""}${esc(t.title)}</h1>
    <div class="card" id="op">
      <div class="post">
        ${avatar(t.author ? t.author.username : "?")}
        <div class="grow">
          <div class="row between"><div>${userLink(t.author)} <span class="meta">&middot; ${esc(timeAgo(t.created_at))}${t.updated_at !== t.created_at ? " (edited)" : ""}</span></div></div>
          <div class="post-body" id="op-body">${richText(t.body)}</div>
          ${t.config_code ? `<div class="code-box"><div class="grow"><div class="meta">Config code</div><div class="code">${esc(t.config_code)}</div></div><button class="btn primary small" id="copy-code">Copy code</button></div>` : ""}
          <div class="row" style="margin-top:10px"><a class="btn small" href="${reportUrl("thread", t.id, t.title)}" target="_blank" rel="noopener">Report this thread</a></div>
          ${mine || isStaff() ? `<div class="staff-bar">
            ${mine ? `<button class="btn small" id="edit-thread">Edit</button>` : ""}
            ${isStaff() ? `<button class="btn small" id="pin">${t.pinned ? "Unpin" : "Pin"}</button><button class="btn small" id="lock">${t.locked ? "Unlock" : "Lock"}</button>` : ""}
            <button class="btn small danger" id="delete-thread">Delete thread</button>
          </div>` : ""}
        </div>
      </div>
    </div>
    <div class="section-title">${(posts || []).length} ${(posts || []).length === 1 ? "reply" : "replies"}</div>
    ${(posts || []).map(p => `
      <div class="card" data-post="${p.id}">
        <div class="post">${avatar(p.author ? p.author.username : "?")}
          <div class="grow">
            <div class="row between"><div>${userLink(p.author)} <span class="meta">&middot; ${esc(timeAgo(p.created_at))}</span></div>
              ${state.me && (p.author_id === state.me.id || isStaff()) ? `<button class="btn small danger" data-delete-post="${p.id}">Delete</button>` : ""}</div>
            <div class="post-body">${richText(p.body)}</div>
          </div>
        </div>
      </div>`).join("")}
    ${canReply ? `<div class="card"><label>Write a reply</label><textarea id="reply" maxlength="5000" placeholder="Say something..."></textarea>
      <div class="row" style="margin-top:10px"><button class="btn primary" id="send-reply">Reply</button><span class="error" id="reply-error"></span></div></div>`
      : state.me ? `<div class="empty">This thread is locked.</div>` : `<div class="empty"><a href="#/login">Log in</a> to reply.</div>`}`);

  const on = (sel, fn) => { const el = document.getElementById(sel); if (el) el.onclick = fn; };
  on("copy-code", () => copy(t.config_code));
  on("pin", async () => { const { error } = await sb.rpc("set_thread_flags", { p_thread: t.id, p_pinned: !t.pinned, p_locked: null }); error ? toast(friendlyError(error)) : route(); });
  on("lock", async () => { const { error } = await sb.rpc("set_thread_flags", { p_thread: t.id, p_pinned: null, p_locked: !t.locked }); error ? toast(friendlyError(error)) : route(); });
  on("delete-thread", async () => {
    if (!confirm("Delete this thread and all its replies?")) return;
    const { error } = await sb.from("threads").delete().eq("id", t.id);
    if (error) toast(friendlyError(error)); else location.hash = "#/c/" + t.category.id;
  });
  on("edit-thread", () => {
    document.getElementById("op-body").innerHTML = `<textarea id="edit-body" maxlength="10000">${esc(t.body)}</textarea>
      <div class="row" style="margin-top:8px"><button class="btn primary small" id="save-edit">Save</button><button class="btn small" id="cancel-edit">Cancel</button><span class="error" id="edit-error"></span></div>`;
    on("cancel-edit", route);
    on("save-edit", async () => {
      const body = document.getElementById("edit-body").value.trim();
      const { error } = await sb.from("threads").update({ body }).eq("id", t.id);
      if (error) document.getElementById("edit-error").textContent = friendlyError(error); else route();
    });
  });
  on("send-reply", async () => {
    const body = document.getElementById("reply").value.trim();
    if (!body) return;
    document.getElementById("send-reply").disabled = true;
    const { error } = await sb.from("posts").insert({ thread_id: t.id, body });
    if (error) { document.getElementById("reply-error").textContent = friendlyError(error); document.getElementById("send-reply").disabled = false; }
    else route();
  });
  document.querySelectorAll("[data-delete-post]").forEach(b => b.onclick = async () => {
    if (!confirm("Delete this reply?")) return;
    const { error } = await sb.from("posts").delete().eq("id", b.dataset.deletePost);
    error ? toast(friendlyError(error)) : route();
  });
}

async function pageNewThread(catId) {
  setActiveNav("forum");
  if (!state.me) return pageLogin("Log in to start a thread.");
  const { data: cat } = await sb.from("categories").select("*").eq("id", catId).maybeSingle();
  if (!cat) return render(`<div class="empty">That category doesn't exist.</div>`);
  if (cat.staff_only && !isStaff()) return render(`<div class="empty">Only staff can post in ${esc(cat.name)}.</div>`);
  render(`
    <div class="card" style="max-width:760px;margin:0 auto">
      <a class="muted small" href="#/c/${esc(cat.id)}">&larr; ${esc(cat.name)}</a>
      <h2 style="margin-top:6px">New thread in ${esc(cat.name)}</h2>
      <label>Title</label><input id="title" maxlength="120" placeholder="Give it a clear title">
      <label>Message</label><textarea id="body" maxlength="10000" placeholder="Write your post..."></textarea>
      <label>Config code ${cat.id === "configs" ? "" : "(optional)"}</label>
      <input id="code" maxlength="12" placeholder="LMG-ABC234 - get one in game: Right Shift > Configs > Share">
      <div class="row" style="margin-top:14px"><button class="btn primary" id="post">Post thread</button><span class="error" id="err"></span></div>
    </div>`);
  document.getElementById("post").onclick = async () => {
    const title = document.getElementById("title").value.trim();
    const body = document.getElementById("body").value.trim();
    const rawCode = document.getElementById("code").value.trim();
    const err = document.getElementById("err");
    let config_code = null;
    if (rawCode) {
      config_code = normalizeCode(rawCode);
      if (!config_code || !CODE_RE.test(config_code)) return err.textContent = "That doesn't look like a config code (LMG-ABC234).";
    } else if (cat.id === "configs") {
      return err.textContent = "Add the config code you want to share.";
    }
    if (title.length < 3) return err.textContent = "Title is too short.";
    if (!body) return err.textContent = "Write a message.";
    document.getElementById("post").disabled = true;
    const { data, error } = await sb.from("threads").insert({ category_id: cat.id, title, body, config_code }).select("id").single();
    if (error) { err.textContent = friendlyError(error); document.getElementById("post").disabled = false; }
    else location.hash = "#/t/" + data.id;
  };
}

async function pageConfigs() {
  setActiveNav("configs");
  render(`
    <div class="row between"><div><h1>Shared configs</h1><div class="muted">Copy a code, then in game: Right Shift &rarr; Configs &rarr; Import.</div></div>
    ${state.me ? `<a class="btn primary" href="#/new/configs">Share yours</a>` : `<a class="btn" href="#/login">Log in to share</a>`}</div>
    <div class="grid three" style="margin-top:16px" id="grid"><div class="empty">Loading...</div></div>`);
  const { data, error } = await sb.from("threads")
    .select("id,title,body,config_code,created_at,reply_count,author:profiles(username,role)")
    .not("config_code", "is", null).order("created_at", { ascending: false }).limit(60);
  const grid = document.getElementById("grid");
  if (error) { grid.innerHTML = `<div class="empty">${esc(friendlyError(error))}</div>`; return; }
  grid.innerHTML = data.length ? data.map(t => `
    <div class="card config-card">
      <a href="#/t/${t.id}"><h3>${esc(t.title)}</h3></a>
      <div class="meta">by ${t.author ? esc(t.author.username) : "deleted user"}${t.author ? roleBadge(t.author.role) : ""} &middot; ${esc(timeAgo(t.created_at))}</div>
      <p class="muted small">${esc(t.body.length > 140 ? t.body.slice(0, 140) + "..." : t.body)}</p>
      <div class="row between"><span class="code">${esc(t.config_code)}</span><button class="btn small primary" data-copy="${esc(t.config_code)}">Copy</button></div>
    </div>`).join("") : `<div class="empty">No configs yet &mdash; share yours and you'll be first on the board.</div>`;
  grid.querySelectorAll("[data-copy]").forEach(b => b.onclick = () => copy(b.dataset.copy));
}

function pageLogin(message) {
  setActiveNav("");
  render(`
    <div class="card form">
      <h2>Log in</h2>
      ${message ? `<p class="muted">${esc(message)}</p>` : ""}
      <label>Email</label><input id="email" type="email" autocomplete="email">
      <label>Password</label><input id="password" type="password" autocomplete="current-password">
      <div class="row" style="margin-top:16px"><button class="btn primary" id="go">Log in</button><a href="#/signup" class="small">No account? Sign up</a></div>
      <div class="error" id="err"></div>
    </div>`);
  document.getElementById("go").onclick = async () => {
    const { error } = await sb.auth.signInWithPassword({
      email: document.getElementById("email").value.trim(),
      password: document.getElementById("password").value,
    });
    if (error) document.getElementById("err").textContent = friendlyError(error);
    else location.hash = "#/forum";
  };
}

function pageSignup() {
  setActiveNav("");
  render(`
    <div class="card form">
      <h2>Create an account</h2>
      <label>Username</label><input id="username" maxlength="20" placeholder="3-20 letters, numbers or _">
      <label>Email</label><input id="email" type="email" autocomplete="email">
      <label>Password</label><input id="password" type="password" autocomplete="new-password" placeholder="At least 8 characters">
      <label class="check"><input type="checkbox" id="consent"> I'm 13 or older, and I agree to the <a href="#/terms">Terms</a>, <a href="#/privacy">Privacy Policy</a> and <a href="#/rules">Community Rules</a>.</label>
      <div class="row" style="margin-top:16px"><button class="btn primary" id="go">Sign up</button><a href="#/login" class="small">Have an account? Log in</a></div>
      <div class="error" id="err"></div><div class="notice" id="ok"></div>
    </div>`);
  document.getElementById("go").onclick = async () => {
    const username = document.getElementById("username").value.trim();
    const email = document.getElementById("email").value.trim();
    const password = document.getElementById("password").value;
    const err = document.getElementById("err");
    err.textContent = "";
    if (!/^[A-Za-z0-9_]{3,20}$/.test(username)) return err.textContent = "Username: 3-20 letters, numbers or _.";
    if (password.length < 8) return err.textContent = "Password must be at least 8 characters.";
    if (!document.getElementById("consent").checked) return err.textContent = "Please tick the box to confirm your age and agree to the terms.";
    const { data: free } = await sb.rpc("username_available", { p_name: username });
    if (!free) return err.textContent = "That username is taken.";
    const { data, error } = await sb.auth.signUp({
      email, password,
      options: { data: { username, consented_at: new Date().toISOString() }, emailRedirectTo: location.origin + location.pathname },
    });
    if (error) return err.textContent = friendlyError(error);
    if (data.session) location.hash = "#/forum";
    else document.getElementById("ok").textContent = "Almost done! Check your email and click the link to confirm your account.";
  };
}

async function pageProfile(name) {
  setActiveNav("");
  const pattern = name.replace(/[\\%_]/g, c => "\\" + c);
  const { data: p } = await sb.from("profiles").select("*").ilike("username", pattern).maybeSingle();
  if (!p) return render(`<div class="empty">No user called ${esc(name)}.</div>`);
  const { data: threads } = await sb.from("threads")
    .select("id,title,pinned,locked,config_code,reply_count,created_at,author:profiles(username,role)")
    .eq("author_id", p.id).order("created_at", { ascending: false }).limit(30);
  const mine = state.me && state.me.id === p.id;
  render(`
    <div class="card"><div class="post">${avatar(p.username)}
      <div class="grow"><h2>${userLink(p)}</h2><div class="meta">Joined ${esc(new Date(p.created_at).toLocaleDateString())}</div>
        <div class="post-body" id="bio">${p.bio ? richText(p.bio) : `<span class="muted">No bio yet.</span>`}</div>
        ${mine ? `<div class="row" style="margin-top:10px"><button class="btn small" id="edit-bio">Edit bio</button><button class="btn small" id="delete-me">Delete my account</button></div>
        <div id="delete-box"></div>` : ""}
      </div></div></div>
    <div class="section-title">Threads by ${esc(p.username)}</div>
    <div class="card list">${(threads || []).length ? threads.map(threadRow).join("") : `<div class="empty">No threads yet.</div>`}</div>`);
  const btn = document.getElementById("edit-bio");
  if (btn) btn.onclick = () => {
    document.getElementById("bio").innerHTML = `<textarea id="bio-text" maxlength="300" style="min-height:80px">${esc(p.bio)}</textarea>
      <div class="row" style="margin-top:8px"><button class="btn primary small" id="save-bio">Save</button><span class="error" id="bio-err"></span></div>`;
    document.getElementById("save-bio").onclick = async () => {
      const { error } = await sb.from("profiles").update({ bio: document.getElementById("bio-text").value.trim() }).eq("id", p.id);
      if (error) document.getElementById("bio-err").textContent = friendlyError(error); else route();
    };
  };
  // deleting your account: type your username to be sure, then it all goes
  const del = document.getElementById("delete-me");
  if (del) del.onclick = () => {
    document.getElementById("delete-box").innerHTML = `
      <div class="card" style="margin-top:10px;padding:12px">
        <p><b>Delete your account?</b> This deletes your login, your email address, your profile and bio, and every thread and reply you posted. It can't be undone.</p>
        <p class="muted">Type <b>${esc(p.username)}</b> to confirm.</p>
        <div class="row"><input id="delete-name" autocomplete="off" style="max-width:220px">
          <button class="btn small" id="delete-go" disabled>Delete everything</button><span class="error" id="delete-err"></span></div>
      </div>`;
    const input = document.getElementById("delete-name"), go = document.getElementById("delete-go");
    input.oninput = () => { go.disabled = input.value.trim().toLowerCase() !== p.username.toLowerCase(); };
    go.onclick = async () => {
      go.disabled = true;
      const { error } = await sb.rpc("delete_my_account");
      if (error) { document.getElementById("delete-err").textContent = friendlyError(error); go.disabled = false; return; }
      await sb.auth.signOut();
      state.me = null;
      location.hash = "#/";
      toast("Your account and everything you posted has been deleted.");
    };
  };
}

async function pageAdmin() {
  setActiveNav("");
  if (!isOwner()) return render(`<div class="empty">Owner only.</div>`);
  const { data: staff } = await sb.from("profiles").select("*").neq("role", "member").order("role");
  render(`
    <h1>Owner panel</h1>
    <div class="grid two">
      <div class="card">
        <h3>Give a role</h3>
        <label>Username</label><input id="who" maxlength="20">
        <label>Role</label>
        <select id="role"><option value="admin">Admin</option><option value="moderator">Moderator</option><option value="member">Member (remove role)</option></select>
        <div class="row" style="margin-top:14px"><button class="btn primary" id="set">Set role</button><span class="error" id="err"></span><span class="notice" id="ok"></span></div>
        <p class="muted small" style="margin-top:14px">Admins and moderators can pin, lock and delete threads, delete replies, and post announcements. Only you can change roles.</p>
      </div>
      <div class="card"><h3>Staff</h3>${(staff || []).map(p => `<div style="padding:6px 0">${userLink(p)}</div>`).join("") || `<div class="muted">Nobody yet.</div>`}
        <div class="row" style="margin-top:14px"><a class="btn small" href="#/new/announcements">Post an announcement</a></div></div>
    </div>`);
  document.getElementById("set").onclick = async () => {
    const { error } = await sb.rpc("set_user_role", { p_username: document.getElementById("who").value.trim(), p_role: document.getElementById("role").value });
    document.getElementById("err").textContent = error ? friendlyError(error) : "";
    document.getElementById("ok").textContent = error ? "" : "Done!";
    if (!error) setTimeout(route, 600);
  };
}


// ---------------------------------------------------------------------------
// legal pages (plain-English drafts - see README, "Before a public launch")
// ---------------------------------------------------------------------------

const LEGAL_UPDATED = "2026-11-26";
const REPORT_REPO = "https://github.com/lmgoffical/Lmg-Client/issues/new";

const LEGAL = {
  terms: `
    <p>Last updated ${LEGAL_UPDATED}. By using the Lmg Client website or the Lmg Client mod, you agree to these terms. If you don't, please don't use them.</p>
    <h3>1. What Lmg Client is</h3>
    <p>Lmg Client is a free visual mod for Minecraft Java Edition 26.3 using Fabric. It changes how the game looks (sky, fog, menus, HUD, cosmetics and a few visual helpers). You need your own legitimately bought copy of Minecraft to play with it.</p>
    <h3>2. Not affiliated with Minecraft</h3>
    <p>Lmg Client is not made by, connected to or endorsed by Mojang AB or Microsoft. "Minecraft" is a trademark of Mojang AB. We use the name only to say what the mod works with.</p>
    <h3>3. Using the mod</h3>
    <p>You can download, install and use Lmg Client for free, for personal, non-commercial play. You may not sell it, charge for it, or share modified copies of it. The full licence is on the <a href="#/licences">Licences</a> page.</p>
    <p>You are responsible for following each server's rules. Some servers don't allow visual helpers that show information through walls, such as freecam or ore glow. Lmg Client keeps those off on multiplayer servers by default, but you're still the one who decides what you use. We are not responsible for bans, penalties or lost progress on any server.</p>
    <h3>4. Accounts on this website</h3>
    <p>You must be 13 or older to make an account. You're responsible for keeping your password safe and for everything that happens on your account. Tell us straight away if you think someone else has it.</p>
    <h3>5. What you post</h3>
    <p>You keep ownership of the posts, configs and bios you add. By posting them you give us permission to store and show them on this website, and to share a config when someone uses its code. Don't post anything illegal, abusive, hateful, or that breaks someone else's rights. The <a href="#/rules">Community Rules</a> say more.</p>
    <p>We can hide or remove content, and suspend or close accounts, that breaks these terms or the rules. Where we can, we'll tell you why.</p>
    <h3>6. Our promises (and limits)</h3>
    <p>The mod and website are provided "as is". We work hard to keep them safe and working, but we can't promise they'll always be available or free of bugs. To the extent the law allows, we aren't liable for losses caused by using them.</p>
    <h3>7. Changes</h3>
    <p>We may update these terms. We'll change the date at the top when we do. If you keep using the site or mod after a change, you accept the new terms.</p>
    <h3>8. Contact</h3>
    <p>Questions about these terms: open an issue on <a href="https://github.com/lmgoffical/Lmg-Client/issues" target="_blank" rel="noopener">GitHub</a>. Please don't post personal information there.</p>`,

  privacy: `
    <p>Last updated ${LEGAL_UPDATED}. This explains what Lmg Client and this website do with information. Short version: the mod doesn't track you, and the website only keeps what it needs to run accounts, the forum and config sharing.</p>
    <h3>The mod</h3>
    <ul>
      <li><b>No analytics, no telemetry, no tracking.</b> The mod doesn't report what you play or click.</li>
      <li><b>Update check.</b> When the game starts, the mod downloads one small file from GitHub to see if a newer version exists. GitHub sees your IP address, as it does for any web request.</li>
      <li><b>Config codes.</b> Only when you press <i>Share</i>, the settings you chose (colours, sizes, toggles - no personal information) are uploaded to our database, which returns a short code. Anyone with that code can download those settings. From version 0.30, your game keeps a secret for each code you share, so <i>Delete all my Lmg data</i> can delete them later. The scrambled network address we use to stop spam is cleared after an hour.</li>
      <li><b>The Lmg Client app</b> downloads from GitHub, Fabric and Modrinth only, and saves its few settings in your user folder. It never asks for or sees your Minecraft password; you sign in with Mojang's own launcher. To say hi, it reads only your player name and ID from the Minecraft Launcher's account file (nothing else in that file is used, kept or sent), and loads your skin's face from Mojang's servers.</li>
      <li><b>Shaders.</b> If you pick a shader pack in Visuals &gt; Cinematic, it's downloaded from Modrinth, which sees your IP address like any download.</li>
      <li><b>Stays on your computer.</b> Your maps, waypoints, saved configs, custom skins and custom models are kept in your Minecraft config folder. We never see them.</li>
      <li><b>Sharing pets and cosmetics (off unless you turn it on).</b> If you switch on <i>Share pets &amp; cosmetics</i>, your Minecraft username and account ID, your pets (including the names you give them) and the Lmg cosmetics you're wearing are saved in our database. Anyone can read them - that's how other Lmg players see them in game. To prove the account is yours, the game asks Mojang to confirm it, the same check Minecraft servers use. Your login token only goes to Mojang, never to us. Switch sharing off and your entry is deleted the next time the game runs.</li>
      <li><b>Friends (off unless you turn it on).</b> If you turn on Friends, the game proves your account with Mojang (same check as above) and we store: your Minecraft username and account ID, a session key (only a scrambled copy), the friends you add and the requests you send, your partner if you pick one, and whether you're online and what you're doing (menus, singleplayer, Realms, or a server). The server's address and name are shown only to your friends, and only while <i>Show my server</i> is on. <i>Appear offline</i> hides you from everyone. <b>Turning Friends off deletes all of this</b> from our database straight away.</li>
      <li><b>Emotes.</b> With Friends on, when you play an emote on a multiplayer server, our server signs it and passes it to other Lmg players on the same server. It goes to a channel named after a scrambled code of the server's address, not the address itself. An emote that lasts (sitting, dancing) is kept for up to 10 minutes so people who arrive later see it. In singleplayer nothing is sent.</li>
      <li><b>Invites (with Friends on).</b> When you invite friends to the server you're on, we store who you invited and when. They see it for 5 minutes, with the server you're on; old invites are deleted within an hour. Nicknames you give friends stay on your computer.</li>
      <li><b>UIDs (only if you press <i>Get mine</i>, or turn on Friends).</b> The game proves your account with Mojang (same check as above), then we save your Minecraft account ID, the number you got and when. Your number is public: anyone can look up the number for an account, and other Lmg players see it on your name tag. Numbers are handed out in order and aren't reused.</li>
      <li><b>Crash reports (we ask first).</b> If the game crashed, the next time it starts it asks whether to send the crash report. If you say yes, the report goes to our server and the developer gets a message about it. A crash report says what went wrong, your Lmg Client and Minecraft versions, your mods and your computer's specs (system, graphics card, memory). Before it leaves your computer, your Minecraft name, account ID, your Windows user folder name, IP addresses and emails are taken out. It's tied to a random number made for your install, not to your account, so we can tell one person crashing a lot from many people crashing. Pick <i>Never send</i> or <i>Always send</i> in <i>Menu &gt; Help &gt; Crash reports</i>. Crash reports are only used to fix crashes.</li>
      <li><b>Delete all my Lmg data.</b> In game, <i>Menu &gt; Help &gt; Delete all my Lmg data</i> deletes everything our server holds about your Minecraft account, straight away: your friends list, requests, partner, invites, online status and sessions; your UID; the pets and cosmetics you shared; and the config codes you shared from that computer. It proves the account is yours with the same Mojang check. Config codes shared before version 0.30 were never linked to anyone, so nothing in them points to you.</li>
      <li><b>Photo mode, winter, the way back after dying, crosshairs, damage numbers, filters and motion blur, PvP stats, hit sounds, lens effects, mist and profiles.</b> These only happen on your screen; photos are saved in your own screenshots folder.</li>
    </ul>
    <h3>The website</h3>
    <ul>
      <li><b>Account details:</b> your username and email address, and a password that is stored in scrambled (hashed) form. We don't see your password.</li>
      <li><b>Your content:</b> forum threads, replies and bios.</li>
      <li><b>Technical logs:</b> the hosting services keep standard logs (such as IP addresses and browser type) for security and to keep the site running.</li>
      <li><b>Login storage:</b> your browser keeps your login so you stay signed in. We don't use advertising or tracking cookies.</li>
    </ul>
    <h3>Who helps run the site</h3>
    <p>Supabase hosts our database and sign-in. GitHub hosts the site and the mod's downloads. Each handles data under its own privacy policy.</p>
    <h3>How long we keep things</h3>
    <p>Accounts and posts stay until you delete them. Config codes stay until whoever shared them deletes them (the scrambled network address we use to stop spam is cleared after an hour). Invites are deleted within an hour. Logs are kept only as long as the hosting services keep them by default.</p>
    <h3>Your choices</h3>
    <p>You can edit or delete your own posts and bio at any time. <b>Delete your website account</b> from your profile page (<i>Delete my account</i>): your login, email address, profile, threads and replies are all deleted straight away. <b>Delete your game data</b> in game with <i>Menu &gt; Help &gt; Delete all my Lmg data</i>. For a copy of what we hold, or if something can't be deleted that way, open a GitHub issue labelled <i>privacy</i> and ask for a private reply. Please don't post your email address in the issue. We'll act on requests within 30 days.</p>
    <h3>Children</h3>
    <p>The website is for people aged 13 and older. If we learn that someone younger has made an account, we'll delete it.</p>
    <h3>Changes</h3>
    <p>If we change how data is handled, we'll update this page and the date at the top.</p>`,

  rules: `
    <p>Last updated ${LEGAL_UPDATED}. The forum is for people who like making Minecraft look good. Keep it that way.</p>
    <ul>
      <li><b>Be decent.</b> No harassment, slurs, hate, threats or targeting people for who they are.</li>
      <li><b>No cheats, hacks or malware.</b> Don't share anything meant to break a server, steal accounts or harm someone's computer.</li>
      <li><b>No selling or trading accounts</b>, and no asking people for their passwords.</li>
      <li><b>Keep it personal.</b> Don't post anyone's private information (addresses, phone numbers, school or work details, email addresses), even as a joke.</li>
      <li><b>Share honestly.</b> Configs should be what they say they are. Don't use a config code to pass off something else.</li>
      <li><b>Don't spam</b> or post the same thing over and over, and don't advertise other sites or products without asking first.</li>
      <li><b>Credit others.</b> If a config, skin or model is someone else's work, say so.</li>
      <li><b>Pet names are public</b> when you share your pets, so the same rules apply to them.</li>
    </ul>
    <h3>Reporting</h3>
    <p>Use the <i>Report this thread</i> link at the top of any thread. It opens a GitHub issue with the thread's link filled in. Please don't add personal details to the report.</p>
    <h3>What happens</h3>
    <p>We read reports and act on them. We might hide a post, lock a thread, or suspend an account. Repeat or serious problems lead to a permanent ban. If you think we got something wrong, tell us in a GitHub issue.</p>`,

  licences: `
    <p>Last updated ${LEGAL_UPDATED}.</p>
    <h3>Lmg Client</h3>
    <p>Copyright &copy; the Lmg Client team. All rights reserved. You may download, install and use Lmg Client for free, for personal, non-commercial play. You may not sell it, charge for it, redistribute it, or distribute modified copies, without written permission. The full text is in the <a href="https://github.com/lmgoffical/Lmg-Client/blob/claude/modest-cray-bg98zr/LICENSE" target="_blank" rel="noopener">LICENSE</a> file.</p>
    <h3>Third-party software</h3>
    <p>The installer fetches these from their own sources, unchanged, and keeps their licences:</p>
    <ul>
      <li><b>Fabric Loader</b> and <b>Fabric API</b>, Apache License 2.0.</li>
      <li><b>Sodium</b>, <b>Lithium</b> and <b>Iris</b>, GNU Lesser General Public License v3.0 (LGPL-3.0).</li>
      <li><b>Essential</b>, downloaded from Modrinth, all rights reserved by its makers. It has its own <a href="https://essential.gg/terms-of-use" target="_blank" rel="noopener">terms</a> and <a href="https://essential.gg/privacy-policy" target="_blank" rel="noopener">privacy policy</a>, which it asks you to accept the first time it starts. You can remove it from the app's Mods tab.</li>
    </ul>
    <p>The full list, with links, is in <a href="https://github.com/lmgoffical/Lmg-Client/blob/claude/modest-cray-bg98zr/THIRD_PARTY_NOTICES.md" target="_blank" rel="noopener">THIRD_PARTY_NOTICES.md</a>.</p>
    <h3>Minecraft</h3>
    <p>Minecraft is a trademark of Mojang AB. Lmg Client is not made by, connected to or endorsed by Mojang AB or Microsoft. You need your own copy of Minecraft to use it.</p>`,
};

function pageChangelog() {
  setActiveNav("");
  render(`<div class="section-head"><h1>Changelog</h1><a class="small" href="https://github.com/lmgoffical/Lmg-Client/commits">every commit on GitHub</a></div>
    <ul class="changelog">${CHANGELOG.map(([v, what]) => `<li><span class="v">v${v}</span><span class="what">${what}</span></li>`).join("")}</ul>`);
}

function pageLegal(title, body) {
  setActiveNav("");
  render(`<div class="card legal"><h1>${esc(title)}</h1>${body}</div>
    <p class="muted small" style="margin-top:12px">Plain-English drafts. <a href="#/terms">Terms</a> &middot; <a href="#/privacy">Privacy</a> &middot; <a href="#/rules">Rules</a> &middot; <a href="#/licences">Licences</a></p>`);
}

function reportUrl(kind, id, title) {
  const t = encodeURIComponent(`Report: ${kind} ${id}`);
  const body = encodeURIComponent(`Reporting ${kind} #${id} (${title || ""})\n${location.origin}${location.pathname}#/t/${id}\n\nWhat's wrong:\n\n(Please don't include personal information here.)`);
  return `${REPORT_REPO}?title=${t}&labels=report&body=${body}`;
}

// ---------------------------------------------------------------------------
// router
// ---------------------------------------------------------------------------

async function route() {
  const parts = (location.hash.replace(/^#\/?/, "") || "").split("/").map(decodeURIComponent);
  const [page, arg] = parts;
  window.scrollTo(0, 0);
  try {
    switch (page) {
      case "": case undefined: return await pageHome();
      case "download": return await pageDownload();
      case "forum": return await pageForum();
      case "c": return await pageCategory(arg);
      case "t": return await pageThread(Number(arg));
      case "new": return await pageNewThread(arg);
      case "configs": return await pageConfigs();
      case "login": return pageLogin();
      case "signup": return pageSignup();
      case "u": return await pageProfile(arg || "");
      case "admin": return await pageAdmin();
      case "changelog": return pageChangelog();
      case "terms": return pageLegal("Terms of use", LEGAL.terms);
      case "privacy": return pageLegal("Privacy policy", LEGAL.privacy);
      case "rules": return pageLegal("Community rules", LEGAL.rules);
      case "licences": return pageLegal("Licences and credits", LEGAL.licences);
      default: return render(`<div class="empty">Page not found. <a href="#/">Go home</a></div>`);
    }
  } catch (e) {
    console.error(e);
    render(`<div class="empty">Couldn't load this page. ${esc(friendlyError(e))}</div>`);
  }
}

window.addEventListener("hashchange", route);

(async () => {
  const { data } = await sb.auth.getSession();
  state.session = data.session;
  await loadMe();
  renderUserbox();
  await route();
  sb.auth.onAuthStateChange(async (event, session) => {
    if (event === "INITIAL_SESSION" || event === "TOKEN_REFRESHED") return;
    state.session = session;
    await loadMe();
    renderUserbox();
    if (event === "SIGNED_IN" || event === "SIGNED_OUT") route();
  });
})();

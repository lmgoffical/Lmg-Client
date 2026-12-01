package dev.lmg.client.gametest;

import dev.lmg.client.LmgConfig;
import dev.lmg.client.screen.FriendsScreen;
import dev.lmg.client.screen.LmgSettingsScreen;
import dev.lmg.client.social.FriendToast;
import dev.lmg.client.social.Social;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Plays the game for real and takes screenshots of each feature.
 * Run: SDL_VIDEO_DRIVER=offscreen LIBGL_ALWAYS_SOFTWARE=1 ./gradlew runClientGameTest
 * Pick what to run with -Dlmg.test=friends,menu (default: everything).
 */
public class ShowcaseTest implements FabricClientGameTest {
	private static final String ONLY = System.getProperty("lmg.test", System.getenv().getOrDefault("LMG_TEST", "all"));

	private static boolean want(String name) {
		return ONLY.equals("all") || ("," + ONLY + ",").contains("," + name + ",");
	}

	@Override
	public void runTest(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.welcomeSeen = true;
			c.showSplash = false;
			c.tourDone = true;
		});
		ctx.getInput().resizeWindow(1280, 720);
		ctx.waitTicks(5);
		if (want("crash")) crashPrompt(ctx);
		if (want("essential")) {
			// with Essential installed next to Lmg: what the menus look like
			ctx.waitTicks(100);
			ctx.runOnClient(mc -> System.out.println("LMGESS mods: essential=" + net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("essential")
					+ " screen=" + (mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName())));
			ctx.takeScreenshot("ess-startup");
			ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.LmgTitleScreen(false)));
			ctx.waitTicks(40);
			ctx.takeScreenshot("ess-lmg-title");
			ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen()));
			ctx.waitTicks(40);
			ctx.runOnClient(mc -> System.out.println("LMGESS vanilla title became: " + mc.gui.screen().getClass().getName()));
			ctx.takeScreenshot("ess-vanilla-title");
			ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.LmgTitleScreen(false)));
			ctx.waitTicks(20);
			ctx.runOnClient(mc -> System.out.println("LMGESS friends opened: " + dev.lmg.client.feature.EssentialLink.openFriends()));
			ctx.waitTicks(60);
			ctx.runOnClient(mc -> System.out.println("LMGESS now showing: " + (mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName())));
			ctx.takeScreenshot("ess-friends");
		}
		if (want("welcome")) {
			int[][] sizes = {{1280, 720}, {1920, 1080}, {854, 480}, {1024, 600}};
			for (int[] sz : sizes) {
				ctx.getInput().resizeWindow(sz[0], sz[1]);
				ctx.waitTicks(5);
				ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.WelcomeScreen(null, true)));
				ctx.waitTicks(30);
				ctx.takeScreenshot("welcome-" + sz[0] + "x" + sz[1]);
			}
			ctx.getInput().resizeWindow(1280, 720);
			ctx.waitTicks(5);
		}
		if (want("titleopts")) titleOptions(ctx);
		if (want("cosclick")) {
			ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.LmgTitleScreen(false)));
			ctx.waitTicks(20);
			ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.CosmeticsScreen(mc.gui.screen())));
			ctx.waitTicks(40);
			clickHatsTab(ctx, "title");
		}

		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runCommand("time set 1000");
			world.getServer().runCommand("weather clear");
			world.getServer().runCommand("gamerule doDaylightCycle false");
			ctx.waitTicks(20);

			if (want("menu")) {
				scene(world);
				world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
				ctx.waitTicks(10);
				world.getConnection().waitForChunksRender();
				page(5, 0);   // Menu > Look, where the weather setting is
				for (var w : new dev.lmg.client.render.MenuSnow.Weather[]{dev.lmg.client.render.MenuSnow.Weather.SNOW,
						dev.lmg.client.render.MenuSnow.Weather.LEAVES, dev.lmg.client.render.MenuSnow.Weather.PETALS,
						dev.lmg.client.render.MenuSnow.Weather.FIREFLIES}) {
					ctx.runOnClient(mc -> LmgConfig.get().menuWeather = w);
					if (w == dev.lmg.client.render.MenuSnow.Weather.FIREFLIES) world.getServer().runCommand("time set 14500");
					ctx.setScreen(() -> new LmgSettingsScreen(null));
					ctx.waitTicks(w == dev.lmg.client.render.MenuSnow.Weather.FIREFLIES ? 40 : 240);
					ctx.takeScreenshot("menu-" + w.name().toLowerCase());
					ctx.setScreen(() -> null);
					ctx.waitTicks(40);   // long enough that the weather starts fresh next time
				}
				ctx.runOnClient(mc -> LmgConfig.get().menuWeather = dev.lmg.client.render.MenuSnow.Weather.AUTO);
				world.getServer().runCommand("time set 1000");
			}
			if (want("friends") || want("partner")) friends(ctx);
			if (want("partner") || want("emotes")) partner(ctx, world);
			if (want("emotes")) emotes(ctx);
			if (want("photo")) photo(ctx, world);
			if (want("avatar")) avatar(ctx, world);
			if (want("petsclimb")) petsClimb(ctx, world);
			if (want("winter")) winter(ctx, world);
			if (want("death")) death(ctx, world);
			if (want("newmenu")) newMenu(ctx, world);
			if (want("tour")) tour(ctx);
			if (want("effects")) effects(ctx, world);
			if (want("items")) items(ctx, world);
			if (want("xhair")) xhair(ctx, world);
			if (want("tourskip")) tourSkip(ctx);
			if (want("v29menu")) v29menu(ctx, world);
			if (want("deletedata")) deleteData(ctx);
			if (want("v29hud")) v29hud(ctx, world);
			if (want("v29world")) v29world(ctx, world);
			if (want("v29photo")) v29photo(ctx, world);
			if (want("cosmetics")) cosmetics(ctx);
			if (want("newcos")) newCosmetics(ctx, world);
			if (want("remade")) remadeCosmetics(ctx, world);
			if (want("cosclick")) cosmeticsClicks(ctx);
			if (want("essential")) {
				ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
				ctx.waitTicks(40);
				ctx.runOnClient(mc -> System.out.println("LMGESS pause screen: " + mc.gui.screen().getClass().getName()));
				ctx.takeScreenshot("ess-pause");
				ctx.setScreen(() -> null);
				ctx.waitTicks(20);
				ctx.takeScreenshot("ess-ingame");
			}
			if (want("zoom")) zoomTest(ctx, world);
			if (want("home")) homeTest(ctx, world);
			if (want("anicape")) animatedCapes(ctx, world);
			if (want("perf")) perf(ctx, world);
			if (want("cosall")) cosAll(ctx, world);
			if (want("skeetdrag")) skeetDrag(ctx);
			if (want("pvp")) pvp(ctx, world);
			if (want("cosface")) cosFace(ctx, world);
		}
		ctx.runOnClient(mc -> LmgConfig.get().welcomeSeen = true);
	}

	private void friends(ClientGameTestContext ctx) {
		// the intro, before friends are switched on
		ctx.runOnClient(mc -> LmgConfig.get().friendsEnabled = false);
		ctx.setScreen(() -> new FriendsScreen(null));
		ctx.waitTicks(30);
		ctx.takeScreenshot("friends-intro");

		// signed in with a test account (Mojang sign-in can't run here)
		String token = testToken();
		if (token == null) return;
		ctx.runOnClient(mc -> {
			LmgConfig.get().friendsEnabled = true;
			try {
				Method m = Social.class.getDeclaredMethod("testSession", UUID.class, String.class);
				m.setAccessible(true);
				m.invoke(null, UUID.fromString("11111111-1111-4111-8111-111111111111"), token);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		ctx.setScreen(() -> new FriendsScreen(null));
		ctx.waitFor(mc -> !Social.state().friends().isEmpty(), 400);
		ctx.waitTicks(40); // faces load
		ctx.takeScreenshot("friends-list");
		// hover the partner row to show its buttons
		ctx.getInput().setCursorPos(640, 462);
		ctx.waitTicks(10);
		ctx.takeScreenshot("friends-hover");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> FriendToast.show(UUID.fromString("22222222-2222-4222-8222-222222222222"), "Mia_Builds", "is online"));
		ctx.waitTicks(25);
		ctx.takeScreenshot("friends-toast");
		ctx.waitTicks(140);
	}

	/** Opens the menu on a group and page next time (0 Visuals, 1 You, 2 Combat, 3 HUD, 4 Social, 5 Menu, 6 Game). */
	static void page(int cat, int page) {
		try {
			var c = LmgSettingsScreen.class.getDeclaredField("lastCat");
			c.setAccessible(true);
			c.setInt(null, cat);
			var p = LmgSettingsScreen.class.getDeclaredField("lastPage");
			p.setAccessible(true);
			((int[]) p.get(null))[cat] = page;
			var q = LmgSettingsScreen.class.getDeclaredField("search");
			q.setAccessible(true);
			q.set(null, null);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	static final UUID MIA = UUID.fromString("22222222-2222-4222-8222-222222222222");

	/** Your partner standing next to you: heart on her name tag, hearts between you, matching outfits. */
	private void partner(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.showOthers = true;
			c.matchPartner = true;
			c.partnerHearts = true;
			c.cosmeticColors.put("wings_butterfly", "#5DA9FF");
			c.cosmeticColors.put("ears_cat", "#5DA9FF");
		});
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> {
			var p = mc.player;
			var mia = new net.minecraft.client.player.RemotePlayer(mc.level, new com.mojang.authlib.GameProfile(MIA, "Mia_Builds"));
			mia.setId(-424242);
			mia.snapTo(p.getX() + 1.3, p.getY(), p.getZ(), 0f, 0f);
			mia.setYHeadRot(-12f);
			mia.setYBodyRot(0f);
			mc.level.addEntity(mia);
			mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
		});
		ctx.waitFor(mc -> dev.lmg.client.sync.AvatarSync.getAlways(MIA) != null, 600);
		ctx.waitTicks(80);
		ctx.takeScreenshot("partner-front");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		ctx.waitTicks(30);
		ctx.takeScreenshot("partner-back");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
	}

	private void emotes(ClientGameTestContext ctx) {
		// the wheel, pointing at Dance
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		ctx.setScreen(dev.lmg.client.screen.EmoteWheelScreen::new);
		ctx.getInput().setCursorPos(795, 492);
		ctx.waitTicks(20);
		ctx.takeScreenshot("emote-wheel");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
		for (dev.lmg.client.emote.Emote e : dev.lmg.client.emote.Emote.values()) {
			ctx.runOnClient(mc -> {
				dev.lmg.client.emote.Emotes.play(e);
				dev.lmg.client.emote.Emotes.remote(MIA, e, System.currentTimeMillis());
			});
			ctx.waitTicks(e == dev.lmg.client.emote.Emote.BOW ? 18 : 14);
			ctx.takeScreenshot("emote-" + e.id);
			ctx.runOnClient(mc -> {
				dev.lmg.client.emote.Emotes.stopMine();
				dev.lmg.client.emote.Emotes.remote(MIA, null, System.currentTimeMillis());
			});
			ctx.waitTicks(4);
		}
	}

	/** A small cherry grove with a pond, so the photos have something to look at. */
	static void scene(TestSingleplayerContext world) {
		var srv = world.getServer();
		String[] cmds = {
				"place feature minecraft:cherry 6 -60 14",
				"place feature minecraft:cherry -7 -60 16",
				"place feature minecraft:cherry 1 -60 22",
				"place feature minecraft:cherry -13 -60 10",
				"place feature minecraft:cherry 13 -60 24",
				"fill -4 -61 8 2 -61 11 minecraft:water",
				"setblock 3 -60 6 minecraft:lantern",
				"time set 12400"};
		for (String c : cmds) {
			System.out.println("[scene] " + c);
			srv.runCommand(c);
		}
		// a natural meadow: petals in patches (different amounts and directions), grass, a few flowers
		srv.runOnServer(server -> {
			var level = server.overworld();
			var rnd = new java.util.Random(42);
			String[] facing = {"north", "south", "east", "west"};
			String[] flowers = {"dandelion", "poppy", "cornflower", "azure_bluet", "oxeye_daisy", "lily_of_the_valley"};
			for (int x = -16; x <= 16; x++) {
				for (int z = 0; z <= 28; z++) {
					var pos = new net.minecraft.core.BlockPos(x, -60, z);
					if (!level.getBlockState(pos).isAir()) continue;
					// patches: petals are thick near the trees and thin out in between
					double patch = Math.sin(x * 0.45 + z * 0.2) * Math.cos(z * 0.38 - x * 0.15);
					double r = rnd.nextDouble();
					String block = null;
					if (patch > 0.15 && r < 0.75) block = "pink_petals[flower_amount=" + (1 + rnd.nextInt(4)) + ",facing=" + facing[rnd.nextInt(4)] + "]";
					else if (r < 0.22) block = "short_grass";
					else if (r < 0.26) block = flowers[rnd.nextInt(flowers.length)];
					if (block == null) continue;
					String cmd = "setblock " + x + " -60 " + z + " minecraft:" + block;
					server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), cmd);
				}
			}
		});
	}

	private void photo(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 5.5 180 0");
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
			dev.lmg.client.emote.Emotes.play(dev.lmg.client.emote.Emote.WAVE);
		});
		ctx.waitTicks(12);
		ctx.setScreen(dev.lmg.client.screen.PhotoModeScreen::new);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			var p = mc.player;
			// in front of you and a bit to the side, looking back at you and the trees
			dev.lmg.client.feature.PhotoMode.place(p.getX() - 1.6, p.getY() + 1.75, p.getZ() - 3.6, -22f, 9f);
			dev.lmg.client.feature.PhotoMode.filter = dev.lmg.client.feature.PhotoMode.Filter.WARM;
			dev.lmg.client.feature.PhotoMode.vignette = 0.45f;
			dev.lmg.client.feature.PhotoMode.fov = 62f;
		});
		ctx.waitTicks(20);
		ctx.takeScreenshot("photo-mode");
		// the photo itself, with a polaroid frame
		ctx.runOnClient(mc -> {
			dev.lmg.client.feature.PhotoMode.frame = dev.lmg.client.feature.PhotoMode.Frame.POLAROID;
			((dev.lmg.client.screen.PhotoModeScreen) mc.gui.screen()).takePhoto();
		});
		ctx.waitTicks(15);
		ctx.takeScreenshot("photo-saved");
		// black and white, film strip, a bit of tilt, panel hidden
		ctx.runOnClient(mc -> {
			dev.lmg.client.feature.PhotoMode.filter = dev.lmg.client.feature.PhotoMode.Filter.MONO;
			dev.lmg.client.feature.PhotoMode.frame = dev.lmg.client.feature.PhotoMode.Frame.FILM;
			dev.lmg.client.feature.PhotoMode.grain = true;
			dev.lmg.client.feature.PhotoMode.roll = 6f;
		});
		ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_H);
		ctx.waitTicks(160);
		ctx.takeScreenshot("photo-mono");
		ctx.runOnClient(mc -> {
			dev.lmg.client.feature.PhotoMode.filter = dev.lmg.client.feature.PhotoMode.Filter.DREAM;
			dev.lmg.client.feature.PhotoMode.frame = dev.lmg.client.feature.PhotoMode.Frame.CINEMA;
			dev.lmg.client.feature.PhotoMode.grain = false;
			dev.lmg.client.feature.PhotoMode.roll = 0f;
		});
		ctx.waitTicks(10);
		ctx.takeScreenshot("photo-dreamy");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
	}

	/** You (and a pet) next to the Right Shift menu, on a 1080p screen. */
	private void avatar(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		ctx.runOnClient(mc -> {
			var c = LmgConfig.get();
			c.menuAvatar = true;
			c.menuOffsetX = 0;
			c.equipped.put("wings", "wings_angel");
			c.equipped.put("hats", "hat_crown");
			c.pets.clear();
			var pet = new dev.lmg.client.pet.PetConfig();
			pet.type = "FOX";
			pet.name = "Ember";
			c.pets.add(pet);
		});
		ctx.getInput().resizeWindow(1920, 1080);
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		page(1, 0);   // You > Outfit
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.getInput().setCursorPos(1500, 300);
		ctx.waitTicks(120);
		ctx.takeScreenshot("menu-avatar");
		// and the fox following you in the world
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
		ctx.waitTicks(60);
		ctx.takeScreenshot("pet-world");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		ctx.setScreen(() -> null);
		ctx.getInput().resizeWindow(1280, 720);
		ctx.waitTicks(10);
	}

	/** "Pets climb on me": they follow, then hop up on your head and shoulders one by one. */
	private void petsClimb(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		ctx.runOnClient(mc -> {
			var c = LmgConfig.get();
			c.pets.clear();
			for (String t : new String[]{"CAT", "FOX", "PARROT"}) {
				var pet = new dev.lmg.client.pet.PetConfig();
				pet.type = t;
				pet.size = 2;
				c.pets.add(pet);
			}
			c.petsClimb = true;
			mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
		});
		ctx.waitTicks(40);
		world.getConnection().waitForChunksRender();
		ctx.takeScreenshot("petsclimb-follow");
		ctx.waitTicks(30);
		ctx.takeScreenshot("petsclimb-hop");
		ctx.waitTicks(150);
		ctx.takeScreenshot("petsclimb-up");
		ctx.waitTicks(320);
		ctx.takeScreenshot("petsclimb-down");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		page(1, 0);   // You > Outfit
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("petsclimb-setting");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> {
			LmgConfig.get().pets.clear();
			LmgConfig.get().petsClimb = false;
		});
		ctx.waitTicks(5);
	}

	/** Snow falling and settling on the grove (only on your screen). */
	private void winter(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("time set 2000");
		world.getServer().runCommand("tp @a -2.5 -60 -3.5 -20 12");
		ctx.runOnClient(mc -> {
			LmgConfig.get().winter = dev.lmg.client.world.Winter.Mode.ALWAYS;
			LmgConfig.get().winterSettles = true;
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
		ctx.waitTicks(10);
		world.getConnection().waitForChunksRender();
		ctx.runOnClient(mc -> LmgConfig.get().winter = dev.lmg.client.world.Winter.Mode.OFF);
		world.getServer().runCommand("weather rain");
		ctx.waitTicks(80);
		ctx.takeScreenshot("winter-vanilla-rain");
		world.getServer().runCommand("weather clear");
		ctx.runOnClient(mc -> LmgConfig.get().winter = dev.lmg.client.world.Winter.Mode.ALWAYS);
		ctx.waitTicks(40);
		ctx.runOnClient(mc -> {
			try {
				var f = dev.lmg.client.world.Winter.class.getDeclaredField("cover");
				f.setAccessible(true);
				f.setFloat(null, 0.45f);   // halfway: speckled
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		ctx.waitTicks(30);
		ctx.takeScreenshot("winter-falling");
		ctx.runOnClient(mc -> dev.lmg.client.world.Winter.settleNow());
		ctx.waitTicks(40);
		ctx.takeScreenshot("winter-settled");
		// from above, to see the snow on the treetops
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
		world.getServer().runCommand("tp @a -2.5 -50 -6.5 -10 35");
		ctx.waitTicks(40);
		ctx.takeScreenshot("winter-trees");
		ctx.runOnClient(mc -> {
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
			LmgConfig.get().winter = dev.lmg.client.world.Winter.Mode.SEASONAL;
		});
	}

	/** Walk somewhere, die, respawn: the trail, the beam, the compass and the maps. */
	private void death(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamerule doImmediateRespawn false");
		world.getServer().runCommand("time set 13500");
		world.getServer().runCommand("tp @a 0.5 -60 0.5");
		ctx.waitTicks(5);
		// a winding walk out to the east
		for (int i = 1; i <= 40; i++) {
			double x = 0.5 + i * 1.2, z = 0.5 + Math.sin(i / 6.0) * 9 + i * 0.4;
			world.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @a %.2f -60 %.2f", x, z));
			ctx.waitTicks(1);
		}
		world.getServer().runCommand("kill @a");
		ctx.waitForScreen(net.minecraft.client.gui.screens.DeathScreen.class);
		ctx.waitTicks(30);
		ctx.clickScreenButton("deathScreen.respawn");
		ctx.waitTicks(20);
		world.getServer().runCommand("tp @a -3.5 -59 -2.5 facing 14 -60 8");
		ctx.waitTicks(40);
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		ctx.takeScreenshot("death-trail");
		ctx.setScreen(() -> new dev.lmg.client.screen.WorldMapScreen(null));
		ctx.waitTicks(30);
		ctx.takeScreenshot("death-map");
		ctx.setScreen(() -> null);
	}

	/** The regrouped menu: a few pages, a long page that scrolls, and the other two styles. */
	private void newMenu(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		ctx.runOnClient(mc -> LmgConfig.get().myUid = 7);
		int[][] pages = {{0, 0}, {0, 2}, {4, 2}, {6, 0}, {1, 1}};
		for (int[] pg : pages) {
			page(pg[0], pg[1]);
			ctx.setScreen(() -> new LmgSettingsScreen(null));
			ctx.waitTicks(25);
			ctx.takeScreenshot("newmenu-" + pg[0] + "-" + pg[1]);
		}
		for (var style : new LmgConfig.MenuStyle[]{LmgConfig.MenuStyle.SKEET, LmgConfig.MenuStyle.NEVERLOSE}) {
			ctx.runOnClient(mc -> LmgConfig.get().menuStyle = style);
			page(0, 2);
			ctx.setScreen(() -> new LmgSettingsScreen(null));
			ctx.waitTicks(25);
			ctx.takeScreenshot("newmenu-" + style.name().toLowerCase());
		}
		ctx.runOnClient(mc -> LmgConfig.get().menuStyle = LmgConfig.MenuStyle.LMG);
		ctx.setScreen(() -> null);
	}

	/** The first-time tour, a few of its steps. */
	private void tour(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> LmgConfig.get().tourDone = false);
		page(0, 0);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		for (int step = 1; step <= 12; step++) {
			if (step == 1 || step == 2 || step == 5 || step == 6 || step == 7 || step == 10) ctx.takeScreenshot("tour-" + step);
			ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
			ctx.waitTicks(12);
		}
		ctx.runOnClient(mc -> System.out.println("[tour] done=" + LmgConfig.get().tourDone));
		ctx.setScreen(() -> null);
	}

	/** The held item presets, and the screen for moving it. */
	private void items(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("time set 1000");
		world.getServer().runCommand("tp @a 0.5 -60 0.5 30 -4");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword[enchantments={sharpness:5}]");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		ctx.waitTicks(30);
		world.getConnection().waitForChunksRender();
		for (dev.lmg.client.feature.ItemLook.Preset p : dev.lmg.client.feature.ItemLook.Preset.values()) {
			ctx.runOnClient(mc -> p.apply(LmgConfig.get()));
			ctx.waitTicks(8);
			ctx.takeScreenshot("items-" + p.name().toLowerCase());
		}
		// LMG_ITEM_TRY="x,y,z,turn,tilt,roll,size;..." tries other looks (for tuning the presets)
		String tries = System.getenv().getOrDefault("LMG_ITEM_TRY", "");
		int n = 0;
		for (String t : tries.split(";")) {
			if (t.isBlank()) continue;
			String[] v = t.split(",");
			ctx.runOnClient(mc -> {
				LmgConfig c = LmgConfig.get();
				c.itemX = Float.parseFloat(v[0]);
				c.itemY = Float.parseFloat(v[1]);
				c.itemZ = Float.parseFloat(v[2]);
				c.itemTurn = Float.parseFloat(v[3]);
				c.itemTilt = Float.parseFloat(v[4]);
				c.itemRoll = Float.parseFloat(v[5]);
				c.itemSize = Float.parseFloat(v[6]);
			});
			ctx.waitTicks(6);
			ctx.takeScreenshot("items-try" + (n++));
		}
		ctx.runOnClient(mc -> dev.lmg.client.feature.ItemLook.Preset.BIG_LOW.apply(LmgConfig.get()));
		ctx.setScreen(() -> new dev.lmg.client.screen.ItemLookScreen(null));
		ctx.waitTicks(15);
		ctx.takeScreenshot("items-screen");
		ctx.runOnClient(mc -> System.out.println("[items] " + dev.lmg.client.screen.ItemLookScreen.describe()));
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> dev.lmg.client.feature.ItemLook.Preset.VANILLA.apply(LmgConfig.get()));
	}

	/** The crosshair editor, the logo crosshair spinning, and a drawing in game. */
	private void xhair(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("time set 1000");
		world.getServer().runCommand("tp @a 0.5 -60 0.5 30 -4");
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.crosshairRgb = 0xFF8FC8;
			c.crosshairSpin = 1;
			c.crosshairSize = 2;
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
		ctx.setScreen(() -> new dev.lmg.client.screen.CrosshairEditorScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("xhair-editor");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> LmgConfig.get().crosshair = LmgConfig.Crosshair.LOGO);
		ctx.waitTicks(10);
		ctx.takeScreenshot("xhair-logo");
		ctx.runOnClient(mc -> LmgConfig.get().crosshair = LmgConfig.Crosshair.DRAWN);
		ctx.waitTicks(10);
		ctx.takeScreenshot("xhair-drawn");
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.crosshair = LmgConfig.Crosshair.VANILLA;
			c.crosshairSpin = 0;
			c.crosshairSize = 1;
		});
	}

	/** Opens the "more options" card of a row on the open menu (what clicking its gear does). */
	private static void openMore(net.minecraft.client.Minecraft mc, String label) {
		try {
			var screen = mc.gui.screen();
			var f = LmgSettingsScreen.class.getDeclaredField("rows");
			f.setAccessible(true);
			for (Object o : (java.util.List<?>) f.get(screen)) {
				var row = (dev.lmg.client.screen.SettingRow) o;
				if (row.getMessage().getString().equals(label)) {
					var m = dev.lmg.client.screen.SettingRow.class.getDeclaredField("more");
					m.setAccessible(true);
					((Runnable) m.get(row)).run();
					return;
				}
			}
			throw new IllegalStateException("no row " + label);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	/** "Delete all my Lmg data": the button, the question, and that it really deletes. */
	private void deleteData(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.myUid = 7;
			c.shareAvatar = true;
			c.friendNicknames.put("00000000-0000-4000-8000-000000000001", "Testy");
		});
		// share a real (throwaway) config so there's something to delete
		String code = dev.lmg.client.config.CloudCodes.share("Delete test", dev.lmg.client.config.ConfigProfiles.codeForCurrent("Delete test")).join();
		System.out.println("[delete] shared " + code);
		page(5, 2);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("delete-help-page");
		ctx.runOnClient(mc -> {
			try {
				var m = LmgSettingsScreen.class.getDeclaredMethod("confirmDeleteAll");
				m.setAccessible(true);
				m.invoke(mc.gui.screen());
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		ctx.waitTicks(10);
		ctx.takeScreenshot("delete-confirm");
		ctx.setScreen(() -> null);
		String[] result = new String[1];
		ctx.runOnClient(mc -> dev.lmg.client.social.DeleteMyData.run(msg -> result[0] = msg));
		for (int i = 0; i < 200 && result[0] == null; i++) ctx.waitTicks(5);
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			System.out.println("[delete] result: " + result[0]);
			System.out.println("[delete] local: uid=" + c.myUid + " share=" + c.shareAvatar + " friends=" + c.friendsEnabled + " nicks=" + c.friendNicknames.size());
		});
		try {
			var p = dev.lmg.client.config.CloudCodes.fetch(code).join();
			System.out.println("[delete] code still there: " + p.name());
		} catch (Exception e) {
			System.out.println("[delete] code gone: " + e.getMessage());
		}
	}

	/** v0.29 menu: search, the new pages, a gear card, low-end mode. */
	private void v29menu(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		ctx.runOnClient(mc -> LmgConfig.get().myUid = 7);
		page(2, 2);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(25);
		ctx.takeScreenshot("v29-crosshair-page");
		ctx.runOnClient(mc -> openMore(mc, "Crosshair"));
		ctx.waitTicks(15);
		ctx.takeScreenshot("v29-crosshair-more");
		ctx.setScreen(() -> null);
		page(2, 3);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("v29-hits-page");
		ctx.runOnClient(mc -> openMore(mc, "Damage numbers"));
		ctx.waitTicks(15);
		ctx.takeScreenshot("v29-damage-more");
		ctx.setScreen(() -> null);
		page(3, 1);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("v29-panels-page");
		page(6, 2);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("v29-fps-page");
		page(0, 2);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(15);
		ctx.getInput().typeChars("colour");
		ctx.waitTicks(15);
		ctx.takeScreenshot("v29-search");
		ctx.runOnClient(mc -> System.out.println("[v29] search rows=" + rowsOf(mc)));
		ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> System.out.println("[v29] after esc screen=" + mc.gui.screen()));
		ctx.runOnClient(mc -> LmgConfig.get().menuStyle = LmgConfig.MenuStyle.SKEET);
		page(2, 2);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("v29-skeet-crosshair");
		ctx.runOnClient(mc -> LmgConfig.get().menuStyle = LmgConfig.MenuStyle.NEVERLOSE);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("v29-nl-crosshair");
		ctx.runOnClient(mc -> openMore(mc, "Crosshair"));
		ctx.waitTicks(15);
		ctx.takeScreenshot("v29-nl-more");
		ctx.runOnClient(mc -> LmgConfig.get().menuStyle = LmgConfig.MenuStyle.LMG);
		// low-end mode on and back off puts things back
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.aurora = LmgConfig.Aurora.PURPLE;
			c.ambient = LmgConfig.Ambient.PETALS;
			dev.lmg.client.feature.Looks.setLowEnd(true);
			String during = c.aurora + "/" + c.ambient;
			dev.lmg.client.feature.Looks.setLowEnd(false);
			System.out.println("[v29] lowend during=" + during + " after=" + c.aurora + "/" + c.ambient);
		});
		ctx.setScreen(() -> null);
	}

	private static String rowsOf(net.minecraft.client.Minecraft mc) {
		try {
			var f = LmgSettingsScreen.class.getDeclaredField("rows");
			f.setAccessible(true);
			StringBuilder b = new StringBuilder();
			for (Object o : (java.util.List<?>) f.get(mc.gui.screen())) b.append(((dev.lmg.client.screen.SettingRow) o).getMessage().getString()).append(", ");
			return b.toString();
		} catch (Exception e) {
			return e.toString();
		}
	}

	/** v0.29 HUD: PvP stats, armour, hotbar style, name tags, hit sound, inventory colour. */
	private void v29hud(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("time set 1000");
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		world.getServer().runCommand("item replace entity @a armor.head with minecraft:diamond_helmet[damage=300]");
		world.getServer().runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
		world.getServer().runCommand("item replace entity @a armor.legs with minecraft:iron_leggings[damage=200]");
		world.getServer().runCommand("item replace entity @a armor.feet with minecraft:diamond_boots[damage=420]");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
		world.getServer().runCommand("item replace entity @a hotbar.1 with minecraft:golden_apple 12");
		world.getServer().runCommand("item replace entity @a hotbar.2 with minecraft:ender_pearl 16");
		world.getServer().runCommand("summon minecraft:zombie 0.5 -60 3.0 {NoAI:1b,Rotation:[180f,0f],Health:200f,CustomName:'Training dummy',CustomNameVisible:1b,Attributes:[{id:\"minecraft:max_health\",base:200}]}");
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.pvpHud = true;
			c.armourHud = true;
			c.armourNumbers = true;
			c.hotbarStyle = LmgConfig.HotbarStyle.LMG;
			c.nameTagBg = LmgConfig.NameTagBg.ACCENT;
			c.crosshair = LmgConfig.Crosshair.CROSS_DOT;
			c.crosshairGap = 3;
			c.crosshairLength = 5;
			c.damageNumbers = true;
			c.damageStyle = LmgConfig.DamageStyle.BUBBLE;
			c.hitSound = LmgConfig.HitSound.DING;
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
		ctx.waitTicks(30);
		world.getConnection().waitForChunksRender();
		ctx.getInput().lookAt(new net.minecraft.core.BlockPos(0, -59, 3));
		ctx.waitTicks(10);
		for (int i = 0; i < 2; i++) {
			ctx.runOnClient(mc -> {
				dev.lmg.client.feature.Visuals.onClick(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
				var z = mc.level.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, mc.player.getBoundingBox().inflate(6)).stream().findFirst().orElse(null);
				if (z != null) {
					dev.lmg.client.feature.Visuals.onAttack(z);
					mc.gameMode.attack(mc.player, z);
				}
			});
			ctx.waitTicks(12);
		}
		ctx.runOnClient(mc -> System.out.println("[v29] combo=" + dev.lmg.client.feature.Visuals.combo() + " reach=" + dev.lmg.client.feature.Visuals.lastReach()));
		ctx.runOnClient(mc -> mc.gui.toastManager().clear());
		ctx.waitTicks(3);
		ctx.takeScreenshot("v29-hud");
		ctx.runOnClient(mc -> {
			LmgConfig.get().hotbarStyle = LmgConfig.HotbarStyle.OUTLINE;
			LmgConfig.get().inventoryTint = 0xB45CFF;
			LmgConfig.get().inventoryTintStrength = 0.3f;
		});
		ctx.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
		ctx.waitTicks(15);
		ctx.takeScreenshot("v29-inventory");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.pvpHud = false;
			c.armourHud = false;
			c.hotbarStyle = LmgConfig.HotbarStyle.VANILLA;
			c.nameTagBg = LmgConfig.NameTagBg.VANILLA;
			c.inventoryTint = -1;
			c.crosshair = LmgConfig.Crosshair.VANILLA;
			c.damageNumbers = false;
			c.hitSound = LmgConfig.HitSound.OFF;
		});
		world.getServer().runCommand("kill @e[type=minecraft:zombie]");
	}

	/** v0.29 world: new skies, mist, leaves and the lens effects. */
	private void v29world(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 30 -4");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		String[][] shots = {{"OCEAN", "1000", "OFF"}, {"GOLDEN", "12000", "LEAVES"}, {"LAVENDER", "23000", "MIST"}};
		for (String[] sh : shots) {
			world.getServer().runCommand("time set " + sh[1]);
			ctx.runOnClient(mc -> {
				LmgConfig c = LmgConfig.get();
				c.skyTheme = LmgConfig.SkyTheme.valueOf(sh[0]);
				c.ambient = LmgConfig.Ambient.valueOf(sh[2]);
				c.ambientAmount = 2;
			});
			ctx.waitTicks(sh[2].equals("OFF") ? 20 : 140);
			ctx.takeScreenshot("v29-sky-" + sh[0].toLowerCase());
		}
		world.getServer().runCommand("time set 1000");
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.skyTheme = LmgConfig.SkyTheme.VANILLA;
			c.ambient = LmgConfig.Ambient.OFF;
			c.lensVignette = 2;
			c.lensGrain = 2;
			c.lensChroma = true;
		});
		ctx.waitTicks(20);
		ctx.takeScreenshot("v29-lens");
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.lensVignette = 0;
			c.lensGrain = 0;
			c.lensChroma = false;
			System.out.println("[v29] applied=" + mc.gameRenderer.getAppliedPostEffects());
		});
	}

	/** v0.29 photo mode: tabs, looks, focus, grid. */
	private void v29photo(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("time set 1000");
		world.getServer().runCommand("tp @a 0.5 -60 0.5 30 -4");
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		ctx.waitTicks(20);
		ctx.runOnClient(mc -> dev.lmg.client.feature.PhotoMode.Look.GOLDEN.apply());
		ctx.setScreen(dev.lmg.client.screen.PhotoModeScreen::new);
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> {
			var p = mc.player;
			// stand back a little, looking at you with the trees behind
			dev.lmg.client.feature.PhotoMode.place(p.getX() - 2.2, p.getY() + 1.6, p.getZ() + 3.2, -153f, 9f);
		});
		ctx.waitTicks(20);
		ctx.takeScreenshot("v29-photo-look");
		ctx.runOnClient(mc -> {
			dev.lmg.client.feature.PhotoMode.grid = true;
			dev.lmg.client.feature.PhotoMode.Look.MINIATURE.apply();
		});
		ctx.waitTicks(15);
		ctx.takeScreenshot("v29-photo-miniature");
		ctx.runOnClient(mc -> {
			dev.lmg.client.feature.PhotoMode.grid = false;
			dev.lmg.client.feature.PhotoMode.Look.CLEAN.apply();
			dev.lmg.client.feature.PhotoMode.focus = dev.lmg.client.feature.PhotoMode.Focus.STRONG;
			System.out.println("[v29] photo applied=" + mc.gameRenderer.getAppliedPostEffects());
		});
		ctx.waitTicks(15);
		ctx.takeScreenshot("v29-photo-focus");
		ctx.runOnClient(mc -> System.out.println("[v29] photo applied2=" + mc.gameRenderer.getAppliedPostEffects()));
		ctx.runOnClient(mc -> dev.lmg.client.feature.PhotoMode.focus = dev.lmg.client.feature.PhotoMode.Focus.OFF);
		ctx.setScreen(() -> null);
	}

	/** The first tour card, with its "No thanks" button. */
	private void tourSkip(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> LmgConfig.get().tourDone = false);
		page(0, 0);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("tourskip-card");
		ctx.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> System.out.println("[tourskip] done=" + LmgConfig.get().tourDone + " screen=" + mc.gui.screen()));
		ctx.setScreen(() -> null);
	}

	/** Crosshair, damage numbers, the hurt colour and a colour filter, with a real hit on a mob. */
	private void effects(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("time set 1000");
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		world.getServer().runCommand("summon minecraft:zombie 0.5 -60 3.0 {NoAI:1b,Rotation:[180f,0f],Health:200f,Attributes:[{id:\"minecraft:max_health\",base:200}]}");
		ctx.runOnClient(mc -> {
			LmgConfig c = LmgConfig.get();
			c.crosshair = LmgConfig.Crosshair.CROSS_DOT;
			c.crosshairRgb = 0x7CF2FF;
			c.damageNumbers = true;
			c.damageRgb = 0xFFD24A;
			c.hurtRgb = 0x3D7BFF;
			dev.lmg.client.feature.Visuals.applyHurtColor();
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
		ctx.waitTicks(30);
		world.getConnection().waitForChunksRender();
		ctx.getInput().lookAt(new net.minecraft.core.BlockPos(0, -59, 3));
		ctx.waitTicks(10);
		for (int i = 0; i < 3; i++) {
			ctx.runOnClient(mc -> {
				var z = mc.level.getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, mc.player.getBoundingBox().inflate(6)).stream().findFirst().orElse(null);
				if (z != null) {
					dev.lmg.client.feature.Visuals.onAttack(z);
					mc.gameMode.attack(mc.player, z);
				}
			});
			ctx.waitTicks(i < 2 ? 12 : 3);
		}
		ctx.takeScreenshot("effects-hit");
		ctx.runOnClient(mc -> LmgConfig.get().worldFilter = dev.lmg.client.feature.PhotoMode.Filter.VIVID);
		ctx.waitTicks(20);
		ctx.takeScreenshot("effects-vivid");
		ctx.runOnClient(mc -> {
			LmgConfig.get().worldFilter = null;
			LmgConfig.get().motionBlur = 3;
		});
		for (int i = 0; i < 10; i++) {
			ctx.getInput().moveCursor(60, 0);
			ctx.waitTicks(1);
		}
		ctx.takeScreenshot("effects-blur");
		ctx.runOnClient(mc -> {
			LmgConfig.get().motionBlur = 0;
			System.out.println("[effects] applied=" + mc.gameRenderer.getAppliedPostEffects());
		});
	}

	/** The colour sliders in Cosmetics, with wings on. */
	private void cosmetics(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			LmgConfig.get().equipped.put("wings", "wings_butterfly");
			LmgConfig.get().cosmeticColors.put("wings_butterfly", "#8A5BFF");
		});
		ctx.setScreen(() -> new dev.lmg.client.screen.CosmeticsScreen(null));
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> {
			try {
				var cs = mc.gui.screen();
				var tab = cs.getClass().getDeclaredField("tab");
				tab.setAccessible(true);
				tab.set(cs, "wings");
				var sel = cs.getClass().getDeclaredField("selected");
				sel.setAccessible(true);
				sel.set(cs, "wings_butterfly");
				var rb = net.minecraft.client.gui.screens.Screen.class.getDeclaredMethod("rebuildWidgets");
				rb.setAccessible(true);
				rb.invoke(cs);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		ctx.waitTicks(30);
		ctx.takeScreenshot("cosmetics-colour");
		ctx.setScreen(() -> null);
	}

	/** The v0.39 remake: every 3D cosmetic and cape, worn in rotating outfits, front and back. */
	private void remadeCosmetics(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		String[] cats = {"hats", "glasses", "faces", "ears", "necks", "backs", "shoulders", "tails", "feet", "wings", "auras", "capes"};
		int outfits = ctx.computeOnClient(mc -> {
			int most = 0;
			for (String cat : cats) most = Math.max(most, dev.lmg.client.cosmetic.CosmeticRegistry.inCategory(cat).size());
			System.out.println("LMGREMADE catalog: " + java.util.Arrays.stream(cats)
					.map(cat -> cat + "=" + dev.lmg.client.cosmetic.CosmeticRegistry.inCategory(cat).size()).toList());
			return most;
		});
		for (int n = 0; n < outfits; n++) {
			final int i = n;
			ctx.runOnClient(mc -> {
				var c = LmgConfig.get();
				c.equipped.clear();
				c.pets.clear();
				StringBuilder worn = new StringBuilder();
				for (String cat : cats) {
					var list = dev.lmg.client.cosmetic.CosmeticRegistry.inCategory(cat);
					// wings and capes fight for the same space, so only wear a cape on every other outfit
					if (list.isEmpty() || (cat.equals("capes") && c.equipped.containsKey("wings") && i % 2 == 0)) continue;
					String id = list.get(i % list.size()).id;
					c.equipped.put(cat, id);
					worn.append(id).append(' ');
				}
				System.out.println("LMGREMADE outfit " + i + ": " + worn);
				mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
			});
			ctx.waitTicks(30);
			ctx.takeScreenshot("remade-" + i + "-front");
			ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			ctx.waitTicks(20);
			ctx.takeScreenshot("remade-" + i + "-back");
		}
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
	}

	/** The v0.35 batch: four outfits made only of new pieces, front and back, and the Tails tab. */
	private void newCosmetics(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		String[][] outfits = {
				{"witch", "hats=hat_witch", "wings=wings_fairy", "tails=tail_cat", "ears=ears_bear", "auras=aura_hearts", "capes=cape_forest"},
				{"dragon", "ears=ears_horns", "wings=wings_dragon", "tails=tail_dragon", "glasses=glasses_star", "auras=aura_flames", "capes=cape_inferno"},
				{"frog", "hats=hat_frog", "glasses=glasses_round", "tails=tail_fox", "auras=aura_leaves", "capes=cape_rainbow"},
				{"tech", "hats=hat_headphones", "glasses=glasses_goggles", "wings=wings_crystal", "tails=tail_robot", "auras=aura_rings", "capes=cape_racer"},
				{"party", "hats=hat_party", "glasses=glasses_heart", "ears=ears_antennae", "tails=tail_devil", "capes=cape_ocean"},
				{"cowboy", "hats=hat_cowboy", "glasses=glasses_monocle", "ears=ears_elf", "tails=tail_bunny", "capes=cape_racer"},
				{"flowers", "hats=hat_flowers", "ears=ears_elf", "wings=wings_fairy", "tails=tail_fox", "auras=aura_leaves", "capes=cape_forest"},
				{"stars", "hats=hat_starcrown", "glasses=glasses_star", "wings=wings_crystal", "tails=tail_cat", "auras=aura_rings", "capes=cape_ocean"},
		};
		for (String[] o : outfits) {
			ctx.runOnClient(mc -> {
				var c = LmgConfig.get();
				c.equipped.clear();
				c.pets.clear();
				for (int i = 1; i < o.length; i++) {
					String[] kv = o[i].split("=");
					c.equipped.put(kv[0], kv[1]);
				}
				mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
			});
			ctx.waitTicks(40);
			ctx.takeScreenshot("newcos-" + o[0] + "-front");
			ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			ctx.waitTicks(30);
			ctx.takeScreenshot("newcos-" + o[0] + "-back");
		}
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		for (String[] tab : new String[][]{{"tails", "tail_fox"}, {"hats", "hat_witch"}, {"capes", "cape_inferno"}}) {
			ctx.runOnClient(mc -> LmgConfig.get().equipped.put(tab[0], tab[1]));
			ctx.setScreen(() -> new dev.lmg.client.screen.CosmeticsScreen(null));
			ctx.waitTicks(10);
			ctx.runOnClient(mc -> {
				try {
					var cs = mc.gui.screen();
					var f = cs.getClass().getDeclaredField("tab");
					f.setAccessible(true);
					f.set(cs, tab[0]);
					var sel = cs.getClass().getDeclaredField("selected");
					sel.setAccessible(true);
					sel.set(cs, tab[1]);
					var rb = net.minecraft.client.gui.screens.Screen.class.getDeclaredMethod("rebuildWidgets");
					rb.setAccessible(true);
					rb.invoke(cs);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
			ctx.waitTicks(40);
			ctx.takeScreenshot("newcos-tab-" + tab[0]);
		}
		ctx.setScreen(() -> null);
	}

	/** A crash report from "last time": the prompt shows on the title screen and Send uploads a cleaned copy. */
	private void crashPrompt(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			try {
				var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("crash-reports");
				java.nio.file.Files.createDirectories(dir);
				String name = mc.getUser().getName();
				String home = System.getProperty("user.home");
				String report = "---- Minecraft Crash Report ----\n// TEST REPORT from the Lmg gametest - please ignore\n\n"
						+ "Description: Rendering screen\n\njava.lang.IllegalStateException: Lmg gametest crash\n"
						+ "\tat dev.lmg.client.screen.LmgHomeScreen.extractRenderState(LmgHomeScreen.java:1)\n"
						+ "\tat net.minecraft.client.gui.screens.Screen.render(Screen.java:1)\n\n"
						+ "-- System Details --\n\tPlayer: " + name + " " + mc.getUser().getProfileId() + "\n"
						+ "\tGame directory: " + home + "/.minecraft\n\tServer: 198.51.100.7:25565\n";
				java.nio.file.Files.writeString(dir.resolve("crash-2026-11-28_lmgtest-client.txt"), report);
				LmgConfig.get().crashesCheckedUpTo = System.currentTimeMillis() - 60_000;
				LmgConfig.get().crashReports = dev.lmg.client.crash.CrashReports.Mode.ASK;
				System.out.println("LMGCRASH cleaned sample: " + dev.lmg.client.crash.CrashReports.clean(report).replace("\n", " | "));
				dev.lmg.client.crash.CrashReports.scan();
				var f = dev.lmg.client.crash.CrashReports.class.getDeclaredField("handled");
				f.setAccessible(true);
				f.setBoolean(null, false);
				mc.gui.setScreen(new dev.lmg.client.screen.LmgTitleScreen(false));
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		ctx.waitTicks(30);
		System.out.println("LMGCRASH screen: " + ctx.computeOnClient(mc -> mc.gui.screen().getClass().getSimpleName()));
		ctx.takeScreenshot("crash-prompt");
		// press Send with the real mouse
		int[] pos = ctx.computeOnClient(mc -> {
			var s = mc.gui.screen();
			for (var c : s.children()) {
				if (c instanceof net.minecraft.client.gui.components.AbstractWidget w && w.getMessage().getString().equals("Send")) {
					double sc = mc.getWindow().getGuiScale();
					return new int[]{(int) ((w.getX() + w.getWidth() / 2) * sc), (int) ((w.getY() + w.getHeight() / 2) * sc)};
				}
			}
			return new int[]{0, 0};
		});
		ctx.getInput().setCursorPos(pos[0], pos[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(100);
		ctx.takeScreenshot("crash-sent");
		System.out.println("LMGCRASH after send: " + ctx.computeOnClient(mc -> {
			try {
				var f = dev.lmg.client.crash.CrashPromptScreen.class.getDeclaredField("message");
				f.setAccessible(true);
				return String.valueOf(f.get(mc.gui.screen()));
			} catch (Exception e) {
				return mc.gui.screen().getClass().getSimpleName();
			}
		}));
		ctx.setScreen(() -> null);
	}

	/** Skeet style: drag the menu by its top bar with the real mouse; the group boxes must come along. */
	private void skeetDrag(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			LmgConfig.get().menuStyle = LmgConfig.MenuStyle.SKEET;
			LmgConfig.get().menuOffsetX = 0;
			LmgConfig.get().menuOffsetY = 0;
			LmgConfig.get().menuAvatar = false;
		});
		page(5, 0);   // Menu > Look (two group boxes)
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(30);
		ctx.takeScreenshot("skeet-before");
		int[] grab = ctx.computeOnClient(mc -> {
			try {
				var s = mc.gui.screen();
				var fx = LmgSettingsScreen.class.getDeclaredField("panelX");
				var fy = LmgSettingsScreen.class.getDeclaredField("panelY");
				fx.setAccessible(true);
				fy.setAccessible(true);
				double sc = mc.getWindow().getGuiScale();
				// a spot on the top bar between Back and the title
				return new int[]{(int) ((fx.getInt(s) + 120) * sc), (int) ((fy.getInt(s) + 3) * sc), (int) sc};
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		var in = ctx.getInput();
		in.setCursorPos(grab[0], grab[1]);
		ctx.waitTicks(2);
		in.holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		for (int i = 1; i <= 10; i++) {
			in.setCursorPos(grab[0] - i * 12, grab[1] + i * 6);
			ctx.waitTicks(1);
		}
		in.releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(10);
		String result = ctx.computeOnClient(mc -> {
			try {
				var s = mc.gui.screen();
				var fx = LmgSettingsScreen.class.getDeclaredField("panelX");
				fx.setAccessible(true);
				var g = dev.lmg.client.screen.MenuSkin.class.getDeclaredField("groups");
				g.setAccessible(true);
				var groups = (java.util.List<?>) g.get(null);
				var first = (dev.lmg.client.screen.MenuSkin.Group) groups.get(0);
				return "panelX " + fx.getInt(s) + ", first box x " + first.x0() + " (gap " + (first.x0() - fx.getInt(s)) + ")";
			} catch (Exception e) {
				return e.toString();
			}
		});
		System.out.println("LMGSKEET after drag: " + result);
		ctx.takeScreenshot("skeet-after");
		// reopen: the gap must be the same as a fresh layout
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		String fresh = ctx.computeOnClient(mc -> {
			try {
				var s = mc.gui.screen();
				var fx = LmgSettingsScreen.class.getDeclaredField("panelX");
				fx.setAccessible(true);
				var g = dev.lmg.client.screen.MenuSkin.class.getDeclaredField("groups");
				g.setAccessible(true);
				var first = (dev.lmg.client.screen.MenuSkin.Group) ((java.util.List<?>) g.get(null)).get(0);
				return "panelX " + fx.getInt(s) + ", first box x " + first.x0() + " (gap " + (first.x0() - fx.getInt(s)) + ")";
			} catch (Exception e) {
				return e.toString();
			}
		});
		System.out.println("LMGSKEET fresh layout: " + fresh);
		ctx.runOnClient(mc -> {
			LmgConfig.get().menuStyle = LmgConfig.MenuStyle.LMG;
			LmgConfig.get().menuOffsetX = 0;
			LmgConfig.get().menuOffsetY = 0;
		});
		ctx.setScreen(() -> null);
	}

	/** Every wing, tail and aura with armour and a cape on: front, back and crouching. Plus the empty Pets screen. */
	private void cosAll(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		String armour = System.getenv().getOrDefault("LMG_ARMOUR", "1");
		if (armour.equals("1")) {
			world.getServer().runCommand("item replace entity @a armor.chest with diamond_chestplate");
			world.getServer().runCommand("item replace entity @a armor.legs with diamond_leggings");
		}
		ctx.runOnClient(mc -> {
			LmgConfig.get().pets.clear();
			LmgConfig.get().animatedCapes = false;
		});
		ctx.setScreen(() -> new dev.lmg.client.screen.PetsScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("cosall-pets-empty");
		ctx.setScreen(() -> null);
		String only = System.getenv().getOrDefault("LMG_COS", "");
		for (String cat : new String[]{"wings", "tails", "auras", "glasses"}) {
			java.util.List<String> ids = ctx.computeOnClient(mc -> {
				java.util.List<String> out = new java.util.ArrayList<>();
				for (var m : dev.lmg.client.cosmetic.CosmeticRegistry.inCategory(cat)) out.add(m.id);
				return out;
			});
			for (String id : ids) {
				if (!only.isEmpty() && !("," + only + ",").contains("," + id + ",")) continue;
				ctx.runOnClient(mc -> {
					var c = LmgConfig.get();
					c.equipped.clear();
					c.equipped.put("capes", "cape_lmg");
					c.equipped.put(cat, id);
					mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
				});
				ctx.waitTicks(15);
				ctx.takeScreenshot("cosall-" + id + "-front");
				ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
				ctx.waitTicks(10);
				ctx.takeScreenshot("cosall-" + id + "-back");
				if (!cat.equals("glasses")) {
					ctx.runOnClient(mc -> mc.options.keyShift.setDown(true));
					ctx.waitTicks(10);
					ctx.takeScreenshot("cosall-" + id + "-crouch");
					ctx.runOnClient(mc -> mc.options.keyShift.setDown(false));
					ctx.waitTicks(5);
				}
			}
		}
		// pause menu with its Cosmetics button, and the glasses moved down with the new setting
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.PauseScreen(true)));
		ctx.waitTicks(20);
		ctx.takeScreenshot("cosall-pause");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> {
			var c = LmgConfig.get();
			c.equipped.clear();
			c.equipped.put("glasses", "glasses_round");
			c.glassesY = 1.5f;
			mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
		});
		ctx.waitTicks(15);
		ctx.takeScreenshot("cosall-glasses-lower");
		ctx.runOnClient(mc -> {
			LmgConfig.get().glassesY = 0f;
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
	}

	/** Everything on at once, standing still in third person for a while, for profiling (LMG_PERF_OFF=1: Lmg extras off). */
	private void perf(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		boolean off = System.getenv("LMG_PERF_OFF") != null;
		ctx.runOnClient(mc -> {
			var c = LmgConfig.get();
			c.equipped.clear();
			c.pets.clear();
			if (!off) {
				// the heaviest of each kind, so cosmetics cost the most they can
				c.equipped.put("capes", "cape_aurora");
				c.equipped.put("wings", "wings_angel");
				c.equipped.put("hats", "hat_crown");
				c.equipped.put("ears", "ears_axolotl");
				c.equipped.put("tails", "tail_robot");
				c.equipped.put("auras", "aura_runes");
				c.equipped.put("glasses", "glasses_pixel");
				for (String type : new String[]{"FOX", "CAT", "PARROT"}) {
					var pet = new dev.lmg.client.pet.PetConfig();
					pet.type = type;
					c.pets.add(pet);
				}
				c.petsClimb = true;
				c.trail = LmgConfig.Trail.SPARKLE;
				c.ambient = LmgConfig.Ambient.FIREFLIES;
				c.aurora = LmgConfig.Aurora.RAINBOW;
				c.winter = dev.lmg.client.world.Winter.Mode.ALWAYS;
				c.minimap = true;
				c.pvpHud = true;
				c.armourHud = true;
				c.potionHud = true;
				c.targetHud = true;
				c.damageNumbers = true;
				c.animatedCapes = true;
			} else {
				c.trail = LmgConfig.Trail.OFF;
				c.ambient = LmgConfig.Ambient.OFF;
				c.aurora = LmgConfig.Aurora.OFF;
				c.winter = dev.lmg.client.world.Winter.Mode.OFF;
				c.minimap = false;
				c.hudEnabled = false;
				c.animatedCapes = false;
			}
			mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
		});
		ctx.waitTicks(100);   // warm up
		long sum = 0;
		int n = 0;
		for (int i = 0; i < 20; i++) {
			ctx.waitTicks(20);
			sum += ctx.computeOnClient(mc -> mc.getFps());
			n++;
		}
		System.out.println("LMGPERF " + (off ? "OFF" : "ON") + ": average " + (sum / n) + " fps over 20 seconds (software rendering here, so only the difference matters)");
		ctx.takeScreenshot("perf-" + (off ? "off" : "on"));
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
	}


	/** Animated capes: the same cape from behind, a moment apart, for a few capes. */
	private void animatedCapes(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		System.out.println("LMGANIM capes animated: " + ctx.computeOnClient(mc -> dev.lmg.client.cosmetic.AnimatedCapes.count()));
		for (String cape : new String[]{"cape_inferno", "cape_void", "cape_sunset", "cape_racer"}) {
			ctx.runOnClient(mc -> {
				LmgConfig.get().equipped.clear();
				LmgConfig.get().equipped.put("capes", cape);
				LmgConfig.get().animatedCapes = true;
				mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
			});
			ctx.waitTicks(20);
			ctx.takeScreenshot("anicape-" + cape + "-a");
			ctx.waitTicks(9);
			ctx.takeScreenshot("anicape-" + cape + "-b");
		}
		ctx.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
	}

	/** The tile home: screenshot, click the Combat tile, Back returns to the tiles, and the Sidebar setting skips it. */
	private void homeTest(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		for (int[] sz : new int[][]{{1280, 720}, {1920, 1080}}) {
			ctx.getInput().resizeWindow(sz[0], sz[1]);
			ctx.waitTicks(5);
			ctx.runOnClient(mc -> {
				LmgConfig.get().menuTiles = true;
				mc.gui.setScreen(dev.lmg.client.screen.LmgSettingsScreen.open(null));
			});
			ctx.waitTicks(30);
			ctx.takeScreenshot("home-" + sz[0]);
		}
		// click the 3rd tile (Combat): first row, third column
		int[] pos = ctx.computeOnClient(mc -> {
			try {
				var hs = mc.gui.screen();
				var m = hs.getClass().getDeclaredMethod("tileRect", int.class);
				m.setAccessible(true);
				int[] r = (int[]) m.invoke(hs, 2);
				double sc = mc.getWindow().getGuiScale();
				return new int[]{(int) ((r[0] + r[2]) / 2 * sc), (int) ((r[1] + r[3]) / 2 * sc), (int) sc};
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		ctx.getInput().setCursorPos(pos[0], pos[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(20);
		String after = ctx.computeOnClient(mc -> {
			try {
				var f = LmgSettingsScreen.class.getDeclaredField("lastCat");
				f.setAccessible(true);
				return mc.gui.screen().getClass().getSimpleName() + " group " + f.getInt(null);
			} catch (Exception e) {
				return String.valueOf(mc.gui.screen());
			}
		});
		System.out.println("LMGHOME after tile click: " + after);
		ctx.takeScreenshot("home-combat");
		ctx.runOnClient(mc -> mc.gui.screen().onClose());   // same as "< Back"
		ctx.waitTicks(10);
		System.out.println("LMGHOME after back: " + ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen() == null ? null : mc.gui.screen().getClass().getSimpleName())));
		ctx.runOnClient(mc -> {
			LmgConfig.get().menuTiles = false;
			mc.gui.setScreen(dev.lmg.client.screen.LmgSettingsScreen.open(null));
		});
		ctx.waitTicks(10);
		System.out.println("LMGHOME with sidebar setting: " + ctx.computeOnClient(mc -> mc.gui.screen().getClass().getSimpleName()));
		ctx.runOnClient(mc -> LmgConfig.get().menuTiles = true);
		ctx.setScreen(() -> null);
		ctx.getInput().resizeWindow(1280, 720);
		ctx.waitTicks(5);
	}

	/** Zoom amount + speed: the Tools page, then how far the zoom gets in a quarter second at two speeds. */
	private void zoomTest(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
		page(6, 1);   // Game > Tools
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(30);
		ctx.takeScreenshot("zoom-settings");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
		for (int speed : new int[]{3, 7}) {
			ctx.runOnClient(mc -> {
				LmgConfig.get().smoothZoom = true;
				LmgConfig.get().motionBlur = 2;   // blur pauses while zooming
				LmgConfig.get().zoomAmount = 8f;
				LmgConfig.get().zoomSpeed = speed;
				dev.lmg.client.feature.LmgKeys.ZOOM.setDown(true);
			});
			ctx.waitTicks(5);
			float f = ctx.computeOnClient(mc -> currentZoom());
			ctx.waitTicks(40);
			float end = ctx.computeOnClient(mc -> currentZoom());
			System.out.println("LMGZOOM speed " + speed + ": after 0.25s " + f + "x, after 2.25s " + end + "x (target 8x)");
			if (speed == 3) {
				ctx.takeScreenshot("zoom-8x");
				System.out.println("LMGZOOM blur while zoomed: " + ctx.computeOnClient(mc -> String.valueOf(dev.lmg.client.render.WorldFilter.blur())));
			}
			ctx.runOnClient(mc -> dev.lmg.client.feature.LmgKeys.ZOOM.setDown(false));
			ctx.waitTicks(60);
		}
	}

	private static float currentZoom() {
		try {
			var f = dev.lmg.client.feature.Zoom.class.getDeclaredField("current");
			f.setAccessible(true);
			return f.getFloat(null);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	/** Real mouse clicks on the Cosmetics screen: a side tab, then a card's + button. */
	private void cosmeticsClicks(ClientGameTestContext ctx) {
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.CosmeticsScreen(mc.gui.screen())));
		ctx.waitTicks(40);
		clickHatsTab(ctx, "world");
	}

	/** Cosmetics cards drawn on you (your skin), for every kind that's worn on you. */
	private void cosFace(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		ctx.runOnClient(mc -> {
			LmgConfig.get().equipped.clear();
			LmgConfig.get().equipped.put("hats", "hat_crown");
		});
		world.getServer().runCommand("item replace entity @a armor.head with diamond_helmet");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with diamond_sword");
		for (String t : new String[]{"hats", "glasses", "faces", "ears", "necks", "shoulders", "tails", "auras", "backs", "feet", "wings"}) {
			ctx.runOnClient(mc -> {
				try {
					var f = dev.lmg.client.screen.CosmeticsScreen.class.getDeclaredField("lastTab");
					f.setAccessible(true);
					f.set(null, t);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
				mc.gui.setScreen(new dev.lmg.client.screen.CosmeticsScreen(null));
			});
			ctx.waitTicks(20);
			ctx.takeScreenshot("cosface-" + t);
		}
		ctx.setScreen(() -> null);
		world.getServer().runCommand("clear @a");
		ctx.runOnClient(mc -> LmgConfig.get().equipped.clear());
	}

	/** The PvP page and its panels: keystrokes, item counter, cooldowns (a real pearl throw), sprint status, totem pops. */
	private void pvp(ClientGameTestContext ctx, TestSingleplayerContext world) {
		scene(world);
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("tp @a 0.5 -60 0.5 0 -60");
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("item replace entity @a hotbar.0 with ender_pearl 16");
		world.getServer().runCommand("item replace entity @a hotbar.1 with golden_apple 5");
		world.getServer().runCommand("item replace entity @a hotbar.2 with enchanted_golden_apple 1");
		world.getServer().runCommand("item replace entity @a hotbar.3 with wind_charge 8");
		world.getServer().runCommand("item replace entity @a hotbar.4 with arrow 30");
		world.getServer().runCommand("item replace entity @a hotbar.5 with spectral_arrow 4");
		world.getServer().runCommand("item replace entity @a hotbar.6 with end_crystal 12");
		world.getServer().runCommand("item replace entity @a weapon.offhand with totem_of_undying");
		world.getServer().runCommand("item replace entity @a inventory.0 with totem_of_undying");
		world.getServer().runCommand("item replace entity @a armor.chest with diamond_chestplate");
		ctx.runOnClient(mc -> {
			var c = LmgConfig.get();
			c.keystrokes = true;
			c.itemCounter = true;
			c.cooldownHud = true;
			c.statusHud = true;
			c.pvpHud = true;
			c.totemPops = true;
			c.equipped.clear();
			c.pets.clear();
			mc.options.toggleSprint().set(true);
			mc.player.getInventory().setSelectedSlot(0);
			mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
		ctx.waitTicks(20);
		// a real pearl throw (straight up), for a real cooldown
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.waitTicks(4);
		// pop a totem: survival, and more damage than you have health
		world.getServer().runCommand("damage @p 100 minecraft:cactus");
		ctx.waitTicks(6);
		ctx.runOnClient(mc -> {
			mc.options.keyUp.setDown(true);
			mc.options.keySprint.setDown(true);
			mc.options.keyAttack.setDown(true);
		});
		ctx.waitTicks(6);
		ctx.takeScreenshot("pvp-hud");
		System.out.println("LMGPVP bounds " + ctx.computeOnClient(mc -> {
			StringBuilder b = new StringBuilder("gui " + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
			for (var e : dev.lmg.client.hud.HudLayout.Element.values()) {
				int[] r = dev.lmg.client.hud.HudLayout.bounds(e);
				if (r != null) b.append(" | ").append(e).append(java.util.Arrays.toString(r)).append(dev.lmg.client.hud.HudLayout.atDefault(e) ? "" : " moved");
			}
			return b.toString();
		}));
		System.out.println("LMGPVP cooldowns=" + ctx.computeOnClient(mc -> ((dev.lmg.client.pvp.CooldownTimes) mc.player.getCooldowns()).lmg$cooldowns().keySet())
				+ " pops(me)=" + ctx.computeOnClient(mc -> dev.lmg.client.pvp.TotemPops.of(mc.player))
				+ " sprinting=" + ctx.computeOnClient(mc -> mc.player.isSprinting())
				+ " totems left=" + ctx.computeOnClient(mc -> mc.player.getInventory().countItem(net.minecraft.world.item.Items.TOTEM_OF_UNDYING)));
		ctx.runOnClient(mc -> {
			mc.options.keyUp.setDown(false);
			mc.options.keySprint.setDown(false);
			mc.options.keyAttack.setDown(false);
		});
		ctx.waitTicks(30);
		System.out.println("LMGPVP after 1.5s cooldowns=" + ctx.computeOnClient(mc -> ((dev.lmg.client.pvp.CooldownTimes) mc.player.getCooldowns()).lmg$cooldowns().keySet()));
		ctx.setScreen(() -> new dev.lmg.client.screen.HudEditorScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("pvp-hud-editor");
		ctx.setScreen(() -> null);
		page(2, 0);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(25);
		ctx.takeScreenshot("pvp-page");
		ctx.runOnClient(mc -> openMore(mc, "Item counter"));
		ctx.waitTicks(15);
		ctx.takeScreenshot("pvp-items-more");
		ctx.setScreen(() -> null);
		page(2, 2);
		ctx.setScreen(() -> new LmgSettingsScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("pvp-crosshair-page");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> {
			var c = LmgConfig.get();
			c.keystrokes = c.itemCounter = c.cooldownHud = c.statusHud = c.pvpHud = false;
			mc.options.toggleSprint().set(false);
		});
		world.getServer().runCommand("gamemode creative @a");
		world.getServer().runCommand("clear @a");
	}

	/**
	 * From the title screen (no world): click "Minecraft Settings", then every button on Minecraft's settings
	 * screen in turn, the way a player would. A crash anywhere here fails the run.
	 */
	private void titleOptions(ClientGameTestContext ctx) {
		// straight after start-up, in fullscreen (as reported), then at common monitor sizes
		ctx.runOnClient(mc -> {
			mc.gui.setScreen(new dev.lmg.client.screen.LmgTitleScreen(false));
			mc.options.fullscreen().set(true);
			mc.getWindow().setFullscreen(true);
		});
		ctx.waitTicks(5);
		System.out.println("LMGOPT fullscreen=" + ctx.computeOnClient(mc -> mc.options.fullscreen().get() + "/exclusive " + mc.getWindow().isExclusiveFullscreen()) + " size="
				+ ctx.computeOnClient(mc -> mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight() + " gui " + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight()));
		clickLabel(ctx, "Minecraft Settings");
		ctx.waitTicks(30);
		ctx.takeScreenshot("titleopts-fullscreen");
		ctx.runOnClient(mc -> {
			mc.getWindow().setFullscreen(false);
			mc.options.fullscreen().set(false);
		});
		ctx.waitTicks(5);
		for (int[] sz : new int[][]{{1366, 768}, {1600, 900}, {1920, 1080}, {2560, 1440}, {3840, 2160}, {1280, 720}}) {
			ctx.getInput().resizeWindow(sz[0], sz[1]);
			ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.LmgTitleScreen(false)));
			ctx.waitTicks(3);
			clickLabel(ctx, "Minecraft Settings");
			ctx.waitTicks(20);
			System.out.println("LMGOPT " + sz[0] + "x" + sz[1] + " -> " + ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen() == null ? null : mc.gui.screen().getClass().getName())));
		}
		ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.LmgTitleScreen(false)));
		ctx.waitTicks(40);
		ctx.takeScreenshot("titleopts-title");
		clickLabel(ctx, "Minecraft Settings");
		ctx.waitTicks(30);
		System.out.println("LMGOPT title -> " + ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen() == null ? null : mc.gui.screen().getClass().getName())));
		ctx.takeScreenshot("titleopts-options");
		java.util.List<String> labels = ctx.computeOnClient(mc -> {
			java.util.List<String> out = new java.util.ArrayList<>();
			for (var c : mc.gui.screen().children()) {
				if (c instanceof net.minecraft.client.gui.components.AbstractWidget b && b.active && b.visible
						&& !(c instanceof net.minecraft.client.gui.components.AbstractSliderButton)) {
					String t = b.getMessage().getString();
					if (!t.isBlank() && !t.equals(net.minecraft.network.chat.CommonComponents.GUI_DONE.getString())) out.add(t);
				}
			}
			return out;
		});
		System.out.println("LMGOPT buttons: " + labels);
		int n = 0;
		for (String label : labels) {
			ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(
					new dev.lmg.client.screen.LmgTitleScreen(false), mc.options)));
			ctx.waitTicks(10);
			clickLabel(ctx, label);
			ctx.waitTicks(30);
			System.out.println("LMGOPT '" + label + "' -> " + ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen() == null ? null : mc.gui.screen().getClass().getName())));
			ctx.takeScreenshot("titleopts-" + (n++));
		}
		// each card on Lmg's Minecraft settings screen (Video, Music & sounds, Controls...)
		int cards = ctx.computeOnClient(mc -> {
			try {
				var f = dev.lmg.client.screen.MinecraftSettingsScreen.class.getDeclaredField("cards");
				f.setAccessible(true);
				var hub = new dev.lmg.client.screen.MinecraftSettingsScreen(new dev.lmg.client.screen.LmgTitleScreen(false));
				mc.gui.setScreen(hub);
				return java.lang.reflect.Array.getLength(f.get(hub));
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		for (int ci = 0; ci < cards; ci++) {
			final int k = ci;
			String name = ctx.computeOnClient(mc -> {
				try {
					var hub = new dev.lmg.client.screen.MinecraftSettingsScreen(new dev.lmg.client.screen.LmgTitleScreen(false));
					mc.gui.setScreen(hub);
					var f = dev.lmg.client.screen.MinecraftSettingsScreen.class.getDeclaredField("cards");
					f.setAccessible(true);
					Object card = java.lang.reflect.Array.get(f.get(hub), k);
					var open = card.getClass().getDeclaredMethod("open");
					open.setAccessible(true);
					@SuppressWarnings("unchecked") var sup = (java.util.function.Supplier<net.minecraft.client.gui.screens.Screen>) open.invoke(card);
					var title = card.getClass().getDeclaredMethod("title");
					title.setAccessible(true);
					mc.gui.setScreen(sup.get());
					return (String) title.invoke(card);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
			ctx.waitTicks(25);
			System.out.println("LMGOPT card '" + name + "' -> " + ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen() == null ? null : mc.gui.screen().getClass().getName())));
			ctx.takeScreenshot("titleopts-card-" + k);
		}
		// every other Lmg screen you can reach from the main menu before playing (items aren't set up yet)
		for (String label : new String[]{"Client", "Cosmetics", "Mods"}) {
			ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.LmgTitleScreen(false)));
			ctx.waitTicks(10);
			clickLabel(ctx, label);
			ctx.waitTicks(30);
			System.out.println("LMGOPT title '" + label + "' -> " + ctx.computeOnClient(mc -> String.valueOf(mc.gui.screen() == null ? null : mc.gui.screen().getClass().getName())));
			ctx.takeScreenshot("titleopts-title-" + label.toLowerCase());
		}
		ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.LmgHomeScreen(new dev.lmg.client.screen.LmgTitleScreen(false))));
		ctx.waitTicks(30);
		ctx.takeScreenshot("titleopts-home");
		int groups = ctx.computeOnClient(mc -> LmgSettingsScreen.groupCount());
		for (int gi = 0; gi < groups; gi++) {
			final int g = gi;
			ctx.runOnClient(mc -> mc.gui.setScreen(LmgSettingsScreen.at(new dev.lmg.client.screen.LmgTitleScreen(false), g, -1)));
			ctx.waitTicks(15);
		}
		ctx.takeScreenshot("titleopts-group-last");
		ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.PetsScreen(new dev.lmg.client.screen.LmgTitleScreen(false))));
		ctx.waitTicks(30);
		ctx.takeScreenshot("titleopts-pets");
		clickLabel(ctx, "+ Add a pet");   // the pet list and the kind picker both draw item icons
		ctx.waitTicks(30);
		ctx.takeScreenshot("titleopts-pets-added");
		ctx.runOnClient(mc -> LmgConfig.get().pets.clear());
		ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.HudEditorScreen(new dev.lmg.client.screen.LmgTitleScreen(false))));
		ctx.waitTicks(30);
		ctx.takeScreenshot("titleopts-hud");
		System.out.println("LMGOPT all title screens done");
		ctx.runOnClient(mc -> mc.gui.setScreen(new dev.lmg.client.screen.LmgTitleScreen(false)));
		ctx.waitTicks(10);
	}

	/** Clicks the middle of the widget on the current screen whose text is exactly this. */
	private void clickLabel(ClientGameTestContext ctx, String label) {
		int[] pos = ctx.computeOnClient(mc -> {
			double sc = mc.getWindow().getGuiScale();
			for (var c : mc.gui.screen().children()) {
				if (c instanceof net.minecraft.client.gui.components.AbstractWidget w && w.getMessage().getString().equals(label)) {
					return new int[]{(int) ((w.getX() + w.getWidth() / 2.0) * sc), (int) ((w.getY() + w.getHeight() / 2.0) * sc)};
				}
			}
			return null;
		});
		if (pos == null) {
			System.out.println("LMGOPT no button called '" + label + "'");
			return;
		}
		ctx.getInput().setCursorPos(pos[0], pos[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
	}

	private void clickHatsTab(ClientGameTestContext ctx, String where) {
		int[] pos = ctx.computeOnClient(mc -> {
			try {
				var cs = mc.gui.screen();
				int x0 = field(cs, "x0"), y0 = field(cs, "y0");
				double sc = mc.getWindow().getGuiScale();
				// the "Hats" tab is the 3rd one: y0 + HEADER(24) + 8 + 2*18, centre +8
				return new int[]{(int) ((x0 + 40) * sc), (int) ((y0 + 24 + 8 + 2 * 18 + 8) * sc), (int) sc};
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		ctx.getInput().setCursorPos(pos[0], pos[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(5);
		String tab = ctx.computeOnClient(mc -> {
			try {
				var f = mc.gui.screen().getClass().getDeclaredField("tab");
				f.setAccessible(true);
				return mc.gui.screen().getClass().getSimpleName() + ":" + f.get(mc.gui.screen());
			} catch (Exception e) {
				return String.valueOf(mc.gui.screen());
			}
		});
		System.out.println("LMGCLICK " + where + " after tab click: " + tab);
		// now the "+" on the first hat card, with partner matching switched on
		ctx.runOnClient(mc -> {
			LmgConfig.get().matchPartner = true;
			LmgConfig.get().equipped.remove("hats");
		});
		int[] plus = ctx.computeOnClient(mc -> {
			try {
				var cs = mc.gui.screen();
				double sc = mc.getWindow().getGuiScale();
				int gx = field(cs, "gridX"), gy = field(cs, "gridY"), cw = field(cs, "CARD_W");
				return new int[]{(int) ((gx + cw - 7) * sc), (int) ((gy + 7) * sc)};
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		ctx.getInput().setCursorPos(plus[0], plus[1]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(60);   // longer than the partner re-match interval
		String hat = ctx.computeOnClient(mc -> LmgConfig.get().equipped.get("hats") + " match=" + LmgConfig.get().matchPartner);
		System.out.println("LMGCLICK " + where + " after + click: " + hat);
		// and back to another tab
		ctx.getInput().setCursorPos(pos[0], pos[1] + 3 * 18 * pos[2]);
		ctx.waitTicks(2);
		ctx.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(5);
		String tab2 = ctx.computeOnClient(mc -> {
			try {
				var f = mc.gui.screen().getClass().getDeclaredField("tab");
				f.setAccessible(true);
				return String.valueOf(f.get(mc.gui.screen()));
			} catch (Exception e) {
				return "?";
			}
		});
		System.out.println("LMGCLICK " + where + " second tab: " + tab2);
		ctx.takeScreenshot("cosclick-" + where);
	}

	private static int field(Object o, String name) throws Exception {
		var f = o.getClass().getDeclaredField(name);
		f.setAccessible(true);
		return f.getInt(o);
	}

	private static String testToken() {
		try {
			Path p = Path.of(System.getenv().getOrDefault("LMG_TEST_TOKENS", ""));
			if (!Files.exists(p)) return null;
			for (String line : Files.readAllLines(p)) {
				String[] parts = line.trim().split("\\s+");
				if (parts.length >= 2 && parts[0].equals("A")) return parts[1];
			}
		} catch (Exception ignored) {
		}
		return null;
	}
}

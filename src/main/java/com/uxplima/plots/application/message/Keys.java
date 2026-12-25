package com.uxplima.plots.application.message;

import com.uxplima.uxmlib.text.message.MessageKey;

public enum Keys implements MessageKey {
    PLOT_SIGN_RATING(
            "plot.sign.rating",
            "<body><plain>%plot_rating%</plain> <dim>out of five, votes: <body><plain>%plot_votes%</plain>"),
    PLOT_SIGN_VISITS(
            "plot.sign.visits", "<dim><plain>%plot_visits%</plain> visitors, level <plain>%plot_level%</plain>"),
    PLOT_SIGN_HONOURS(
            "plot.sign.honours",
            "<dim>wins: <plain>%plot_honours%</plain><dim>, best <plain>%plot_honours_best%</plain>"),
    PLOT_SIGN_TIPS("plot.sign.tips", "<dim>tipped <plain>%plot_tips%</plain>"),
    USAGE("admin.usage", "<tag:'PLOTS'> <body>Add <value>help<body> after this command to see everything it does."),
    VERSION("admin.version", "<tag:'PLOTS'> <body>uxmPlots <value><version>"),
    RELOADED("admin.reloaded", "<tag:'PLOTS'> <body>The configuration is loaded again, in <value><ms><body> ms."),
    RELOAD_FAILED("admin.reload-failed", "<etag:'ERROR'> <body>The reload failed. The console holds the reason."),

    PLOT_CLAIMED("plot.claimed", "<tag:'PLOTS'> <body>This plot is yours. It is <value><plot><body>."),
    PLOT_CLAIM_TAKEN("plot.claim-taken", "<etag:'ERROR'> <body>This plot belongs to <value><owner><body>."),
    PLOT_CLAIM_WORLD_LIMIT(
            "plot.claim-world-limit",
            "<etag:'ERROR'> <body>You hold every plot this world allows you, which is <value><limit><body>."),
    PLOT_CLAIM_TOTAL_LIMIT(
            "plot.claim-total-limit",
            "<etag:'ERROR'> <body>You hold every plot you may hold, which is <value><limit><body>."),
    PLOT_ABANDON_UNPHOTOGRAPHED(
            "plot.abandon-unphotographed",
            "<etag:'ERROR'> <body>A picture of the plot could not be taken, so it was not given up. Try again in"
                    + " a moment."),
    PLOT_ABANDON_ASK(
            "plot.abandon-ask",
            "<warn>This gives the plot away: the build, the ratings, the guestbook and the tips go with it, and none of it comes back. Type <value><command><warn> again within 15 seconds to do it."),
    PLOT_ABANDONED("plot.abandoned", "<tag:'PLOTS'> <body>You gave <value><plot><body> back."),
    PLOT_ABANDON_NOT_OWNER(
            "plot.abandon-not-owner", "<etag:'ERROR'> <body>Only <value><owner><body> can give this plot back."),
    PLOT_NOT_CLAIMED("plot.not-claimed", "<etag:'ERROR'> <body>Nobody owns this plot yet."),
    PLOT_NOT_IN_A_PLOT("plot.not-in-a-plot", "<etag:'ERROR'> <body>You are standing on a road. Step onto a plot."),
    PLOT_NOT_A_PLOT_WORLD("plot.not-a-plot-world", "<etag:'ERROR'> <body>There are no plots in this world."),

    PLOT_INFO_HEADER("plot.info.header", "<h:'This plot'>"),
    PLOT_INFO_ID("plot.info.id", "<muted>where<body>  <value><plot>"),
    PLOT_INFO_OWNER("plot.info.owner", "<muted>owner<body>  <value><owner>"),
    PLOT_INFO_NAME("plot.info.name", "<muted>name<body>  <value><name>"),
    PLOT_INFO_CLAIMED("plot.info.claimed", "<muted>claimed<body>  <value><when>"),
    PLOT_INFO_MEMBERS("plot.info.members", "<muted>members<body>  <value><members>"),
    PLOT_INFO_BANNED("plot.info.banned", "<muted>banned<body>  <value><banned>"),
    PLOT_VIEWING_PART(
            "plot.viewing.part",
            "<tag:'PLOTS'> <body>This build covers more than one plot. The one it was entered from is shown here."),
    PLOT_SNAPSHOT_OTHER_SHAPE(
            "plot.snapshot.other-shape",
            "<etag:'ERROR'> <body><value><name><body> was taken when this build had another shape. Putting it back"
                    + " would write over ground that is not part of it now."),
    PLOT_INFO_REDSTONE_PAUSED(
            "plot.info.redstone-paused",
            "<muted>redstone<body>  <value>switched off<body> for running too fast, back on by itself soon"),
    PLOT_INFO_NOBODY("plot.info.nobody", "<dim>nobody"),
    PLOT_INFO_SEPARATOR("plot.info.separator", "<dim>, "),
    PLOT_GRADE_WORD_BUILD("plot.grade-word.build", "build"),
    PLOT_GRADE_WORD_INTERACT("plot.grade-word.interact", "interact"),
    PLOT_GRADE_WORD_CONTAINER("plot.grade-word.container", "containers"),
    PLOT_GRADE_WORD_SETTINGS("plot.grade-word.settings", "settings"),
    PLOT_GRADE_WORD_SEPARATOR("plot.grade-word.separator", ", "),
    PLOT_FLAG_NAME_BREAK("plot.flag-name.break", "break"),
    PLOT_FLAG_NAME_PLACE("plot.flag-name.place", "place"),
    PLOT_FLAG_NAME_PVP("plot.flag-name.pvp", "pvp"),
    PLOT_FLAG_NAME_PVE("plot.flag-name.pve", "pve"),
    PLOT_FLAG_NAME_EXPLOSIONS("plot.flag-name.explosions", "explosions"),
    PLOT_FLAG_NAME_FIRE_SPREAD("plot.flag-name.fire-spread", "fire spread"),
    PLOT_FLAG_NAME_VEHICLE_USE("plot.flag-name.vehicle-use", "vehicles"),
    PLOT_FLAG_NAME_TNT_PLACING("plot.flag-name.tnt-placing", "TNT placing"),
    PLOT_FLAG_NAME_ICE_FORM("plot.flag-name.ice-form", "ice forming"),
    PLOT_FLAG_NAME_SNOW_FORM("plot.flag-name.snow-form", "snow forming"),
    PLOT_FLAG_NAME_GRASS_GROW("plot.flag-name.grass-grow", "grass growth"),
    PLOT_FLAG_NAME_CROP_GROW("plot.flag-name.crop-grow", "crop growth"),
    PLOT_FLAG_NAME_VINE_GROW("plot.flag-name.vine-grow", "vine growth"),
    PLOT_FLAG_NAME_LEAF_DECAY("plot.flag-name.leaf-decay", "leaf decay"),
    PLOT_FLAG_NAME_WATER_FLOW("plot.flag-name.water-flow", "water flow"),
    PLOT_FLAG_NAME_LAVA_FLOW("plot.flag-name.lava-flow", "lava flow"),
    PLOT_FLAG_NAME_REDSTONE("plot.flag-name.redstone", "redstone"),
    PLOT_FLAG_NAME_PRESSURE_PLATE("plot.flag-name.pressure-plate", "pressure plates"),
    PLOT_FLAG_NAME_DOOR("plot.flag-name.door", "doors"),
    PLOT_FLAG_NAME_LEVER("plot.flag-name.lever", "levers"),
    PLOT_FLAG_NAME_BUTTONS("plot.flag-name.buttons", "buttons"),
    PLOT_FLAG_NAME_ITEM_DROP("plot.flag-name.item-drop", "dropping items"),
    PLOT_FLAG_NAME_ITEM_PICKUP("plot.flag-name.item-pickup", "picking up items"),
    PLOT_FLAG_NAME_MOB_SPAWNING("plot.flag-name.mob-spawning", "mob spawning"),
    PLOT_FLAG_NAME_ENTRY("plot.flag-name.entry", "entry"),
    PLOT_FLAG_NAME_HOSTILE_DAMAGE("plot.flag-name.hostile-damage", "hostile damage"),
    PLOT_FLAG_NAME_HUNGER("plot.flag-name.hunger", "hunger"),
    PLOT_FLAG_NAME_FALL_DAMAGE("plot.flag-name.fall-damage", "fall damage"),
    PLOT_FLAG_NAME_FLY("plot.flag-name.fly", "flying"),
    PLOT_FLAG_NAME_ITEM_FRAME_USE("plot.flag-name.item-frame-use", "item frames"),
    PLOT_FLAG_NAME_ARMOUR_STAND_USE("plot.flag-name.armour-stand-use", "armour stands"),
    PLOT_FLAG_NAME_PORTAL_USE("plot.flag-name.portal-use", "portals"),
    PLOT_FLAG_NAME_CHAT("plot.flag-name.chat", "chat"),
    PLOT_FLAG_NAME_HOLOGRAM("plot.flag-name.hologram", "hologram"),
    PLOT_FLAG_DESCRIPTION_BREAK(
            "plot.flag-description.break", "Whether blocks may be broken here, whoever is trusted."),
    PLOT_FLAG_DESCRIPTION_PLACE(
            "plot.flag-description.place", "Whether blocks may be placed here, whoever is trusted."),
    PLOT_FLAG_DESCRIPTION_PVP("plot.flag-description.pvp", "Whether players may fight each other here."),
    PLOT_FLAG_DESCRIPTION_PVE("plot.flag-description.pve", "Whether players may hurt animals and mobs here."),
    PLOT_FLAG_DESCRIPTION_EXPLOSIONS("plot.flag-description.explosions", "Whether an explosion may take blocks out."),
    PLOT_FLAG_DESCRIPTION_FIRE_SPREAD("plot.flag-description.fire-spread", "Whether fire spreads from block to block."),
    PLOT_FLAG_DESCRIPTION_VEHICLE_USE("plot.flag-description.vehicle-use", "Whether boats and minecarts may be used."),
    PLOT_FLAG_DESCRIPTION_TNT_PLACING("plot.flag-description.tnt-placing", "Whether TNT may be placed."),
    PLOT_FLAG_DESCRIPTION_ICE_FORM("plot.flag-description.ice-form", "Whether water freezes into ice."),
    PLOT_FLAG_DESCRIPTION_SNOW_FORM("plot.flag-description.snow-form", "Whether snow settles."),
    PLOT_FLAG_DESCRIPTION_GRASS_GROW("plot.flag-description.grass-grow", "Whether dirt turns into grass."),
    PLOT_FLAG_DESCRIPTION_CROP_GROW("plot.flag-description.crop-grow", "Whether crops grow."),
    PLOT_FLAG_DESCRIPTION_VINE_GROW("plot.flag-description.vine-grow", "Whether vines spread."),
    PLOT_FLAG_DESCRIPTION_LEAF_DECAY(
            "plot.flag-description.leaf-decay", "Whether leaves fall when the tree under them goes."),
    PLOT_FLAG_DESCRIPTION_WATER_FLOW("plot.flag-description.water-flow", "Whether water flows."),
    PLOT_FLAG_DESCRIPTION_LAVA_FLOW("plot.flag-description.lava-flow", "Whether lava flows."),
    PLOT_FLAG_DESCRIPTION_REDSTONE("plot.flag-description.redstone", "Whether redstone runs at all."),
    PLOT_FLAG_DESCRIPTION_PRESSURE_PLATE(
            "plot.flag-description.pressure-plate", "Whether a pressure plate fires when somebody stands on it."),
    PLOT_FLAG_DESCRIPTION_DOOR("plot.flag-description.door", "Whether doors, gates and trapdoors may be opened."),
    PLOT_FLAG_DESCRIPTION_LEVER("plot.flag-description.lever", "Whether levers may be pulled."),
    PLOT_FLAG_DESCRIPTION_BUTTONS("plot.flag-description.buttons", "Whether buttons may be pressed."),
    PLOT_FLAG_DESCRIPTION_ITEM_DROP("plot.flag-description.item-drop", "Whether items may be dropped."),
    PLOT_FLAG_DESCRIPTION_ITEM_PICKUP("plot.flag-description.item-pickup", "Whether items may be picked up."),
    PLOT_FLAG_DESCRIPTION_MOB_SPAWNING("plot.flag-description.mob-spawning", "Whether mobs spawn on their own."),
    PLOT_FLAG_DESCRIPTION_ENTRY(
            "plot.flag-description.entry", "Whether anybody but the owner and the members may come in."),
    PLOT_FLAG_DESCRIPTION_HOSTILE_DAMAGE(
            "plot.flag-description.hostile-damage", "Whether hostile mobs may hurt players here."),
    PLOT_FLAG_DESCRIPTION_HUNGER("plot.flag-description.hunger", "Whether players grow hungry here."),
    PLOT_FLAG_DESCRIPTION_FALL_DAMAGE("plot.flag-description.fall-damage", "Whether a fall hurts here."),
    PLOT_FLAG_DESCRIPTION_FLY("plot.flag-description.fly", "Whether anybody may fly here."),
    PLOT_FLAG_DESCRIPTION_ITEM_FRAME_USE(
            "plot.flag-description.item-frame-use", "Whether item frames and paintings may be used."),
    PLOT_FLAG_DESCRIPTION_ARMOUR_STAND_USE(
            "plot.flag-description.armour-stand-use", "Whether armour stands may be dressed."),
    PLOT_FLAG_DESCRIPTION_PORTAL_USE("plot.flag-description.portal-use", "Whether portals may be used."),
    PLOT_FLAG_DESCRIPTION_CHAT(
            "plot.flag-description.chat", "Whether the people standing here have a chat of their own."),
    PLOT_FLAG_DESCRIPTION_HOLOGRAM("plot.flag-description.hologram", "Whether the sign over this plot is shown."),
    PLOT_INFO_UNCLAIMED("plot.info.unclaimed", "<tag:'PLOTS'> <body><value><plot><body> is free. Claim it."),

    PLOT_AUTO_NONE_FREE(
            "plot.auto-none-free",
            "<etag:'ERROR'> <body>Every plot near you is taken. Walk somewhere else and try again."),
    PLOT_TELEPORTED("plot.teleported", "<tag:'PLOTS'> <body>You are at <value><plot><body>."),
    PLOT_TELEPORT_FAILED("plot.teleport-failed", "<etag:'ERROR'> <body>You could not be sent there."),
    PLOT_NONE_OF_YOUR_OWN("plot.none-of-your-own", "<etag:'ERROR'> <body>You have no plot yet."),
    PLOT_NO_SUCH_PLOT_OF_YOURS(
            "plot.no-such-plot-of-yours",
            "<etag:'ERROR'> <body>You have no plot number <value><index><body>. Plots you hold: <value><count><body>."),
    PLOT_SEVERAL_NAMED(
            "plot.several-named",
            "<etag:'ERROR'> <body>More than one plot is called <value><input><body>: <value><plots><body>."
                    + " Say which one."),
    PLOT_UNKNOWN_PLOT("plot.unknown-plot", "<etag:'ERROR'> <body><value><input><body> is not a plot."),
    PLOT_UNKNOWN_PLAYER("plot.unknown-player", "<etag:'ERROR'> <body>This server has never seen <value><name><body>."),
    PLOT_VISIT_UNKNOWN(
            "plot.visit-unknown",
            "<etag:'ERROR'> <body>Nobody here is called <value><input><body>, and no plot is either."),
    PLOT_THEY_HAVE_NONE("plot.they-have-none", "<etag:'ERROR'> <body><value><name><body> has no plot."),
    PLOT_BANNED_FROM_IT("plot.banned-from-it", "<etag:'ERROR'> <body>You are not welcome on this plot."),

    PLOT_TRUSTED(
            "plot.trusted",
            "<tag:'PLOTS'> <body><value><player><body> may now use this plot for: <value><grades><body>."),
    PLOT_UNTRUSTED("plot.untrusted", "<tag:'PLOTS'> <body><value><player><body> may do nothing here any more."),
    PLOT_UNTRUST_NOT_A_MEMBER(
            "plot.untrust-not-a-member", "<etag:'ERROR'> <body><value><player><body> was never trusted here."),
    PLOT_UNTRUST_OWNER_ONLY(
            "plot.untrust-owner-only",
            "<etag:'ERROR'> <body>Only the owner can take that away from somebody they trusted with the settings."),
    PLOT_TRUST_THE_OWNER("plot.trust-the-owner", "<etag:'ERROR'> <body>The owner already does everything here."),
    PLOT_TRUST_OWNER_ONLY_GRADE(
            "plot.trust-owner-only-grade", "<etag:'ERROR'> <body>Only the owner can hand out <value><grade><body>."),
    PLOT_TRUST_BANNED(
            "plot.trust-banned",
            "<etag:'ERROR'> <body><value><player><body> is banned from this plot. Let them back in first."),
    PLOT_NOT_YOURS_TO_SET("plot.not-yours-to-set", "<etag:'ERROR'> <body>You cannot change this plot's settings."),
    PLOT_OWNER_ONLY("plot.owner-only", "<etag:'ERROR'> <body>Only the owner can do that."),
    PLOT_BANNED("plot.banned", "<tag:'PLOTS'> <body><value><player><body> is no longer welcome here."),
    PLOT_BAN_THE_OWNER("plot.ban-the-owner", "<etag:'ERROR'> <body>You cannot ban yourself from your own plot."),
    PLOT_BAN_THEY_ARE_STAFF(
            "plot.ban-they-are-staff",
            "<etag:'ERROR'> <body><value><player><body> reads every plot on this server, so a ban would not"
                    + " keep them out."),
    PLOT_BAN_ALREADY("plot.ban-already", "<etag:'ERROR'> <body><value><player><body> is already banned."),
    PLOT_UNBANNED("plot.unbanned", "<tag:'PLOTS'> <body><value><player><body> may come in again."),
    PLOT_UNBAN_NOT_BANNED("plot.unban-not-banned", "<etag:'ERROR'> <body><value><player><body> is not banned."),
    PLOT_NAMED("plot.named", "<tag:'PLOTS'> <body>This plot is called <value><name><body> now."),
    PLOT_NAME_TAKEN_OFF("plot.name-taken-off", "<tag:'PLOTS'> <body>This plot has no name any more."),
    PLOT_NAME_REFUSED("plot.name-refused", "<etag:'ERROR'> <body><subtext><reason>"),
    PLOT_CLEAR_ASK(
            "plot.clear.ask",
            "<warn>This takes everything you have built on this plot down and cannot be undone. The ground stays. Type <value><command><warn> again within 15 seconds to go ahead."),
    PLOT_CLEAR_STARTED("plot.clear.started", "<tag:'PLOTS'> <body>Clearing <value><plot><body>. This takes a moment."),
    PLOT_CLEAR_DONE(
            "plot.clear.done",
            "<tag:'PLOTS'> <body><value><plot><body> is clear and the ground is as you left it. <muted>Blocks changed: <changed>."),
    PLOT_CLEAR_FAILED(
            "plot.clear.failed", "<etag:'ERROR'> <body>The work stopped early. The console holds the reason."),
    ADMIN_BENCH_NO_SUCH_CONTEST(
            "admin.bench.no-such-contest", "<etag:'ERROR'> <body>There is no contest called <value><input><body>."),
    ADMIN_BENCH_PHASE_ENDED(
            "admin.bench.phase-ended",
            "<tag:'PLOTS'> <body><value><contest><body> has left <value><phase><body>. The next phase starts now."),
    ADMIN_BENCH_TAKEN_BACK(
            "admin.bench.taken-back", "<tag:'PLOTS'> <body>The plot is taken back from its owner. The blocks stay."),
    ADMIN_DESIGN_LIST_HEADER("admin.design.list.header", "<h:'Designs'>"),
    ADMIN_DESIGN_LIST_LINE("admin.design.list.line", "<value><design><body>  draws <value><worlds>"),
    ADMIN_DESIGN_LIST_UNUSED("admin.design.list.unused", "<value><design><dim>  draws no world yet"),
    ADMIN_DESIGN_LIST_NONE(
            "admin.design.list.none",
            "<dim>There is no design in designs/. Save one in game, or import a PlotSquared template."),
    ADMIN_DESIGN_BAD_NAME(
            "admin.design.bad-name",
            "<etag:'ERROR'> <body><value><input><body> cannot name a design. Use lower case letters, digits, - and _, up to 32."),
    ADMIN_DESIGN_IN_USE(
            "admin.design.in-use",
            "<etag:'ERROR'> <body>A world is drawn with <value><design><body>, so it is not written over. Use another name."),
    ADMIN_DESIGN_NO_FILE(
            "admin.design.no-file", "<etag:'ERROR'> <body>There is no file called <value><file><body> in designs/."),
    ADMIN_DESIGN_IMPORT_FAILED(
            "admin.design.import-failed",
            "<etag:'ERROR'> <body><value><file><body> could not be imported. The console holds the reason."),
    ADMIN_DESIGN_IMPORTED(
            "admin.design.imported",
            "<tag:'PLOTS'> <body>The design <value><design><body> is in, for plots of <value><plot><body> and roads of <value><road><body>. <value><file><body> is written; restart the server to create the world."),
    ADMIN_DESIGN_IMPORTED_KEPT(
            "admin.design.imported-kept",
            "<tag:'PLOTS'> <body>The design <value><design><body> is in, for plots of <value><plot><body> and roads of <value><road><body>. <value><file><body> already exists and is left as it is."),
    ADMIN_DESIGN_NOT_IN_A_PLOT_WORLD(
            "admin.design.not-in-a-plot-world",
            "<etag:'ERROR'> <body>Stand on a plot in a plot world to save its design."),
    ADMIN_DESIGN_TOO_LARGE(
            "admin.design.too-large",
            "<etag:'ERROR'> <body>A plot and its roads this large are too much to save at once."),
    ADMIN_DESIGN_SAVING(
            "admin.design.saving", "<tag:'PLOTS'> <body>Reading this plot and its roads into <value><design><body>."),
    ADMIN_DESIGN_SAVE_FAILED(
            "admin.design.save-failed",
            "<etag:'ERROR'> <body><value><design><body> could not be saved. The console holds the reason."),
    ADMIN_DESIGN_NOTHING(
            "admin.design.nothing",
            "<etag:'ERROR'> <body>Nothing here differs from the plain world, so there is no design to save."),
    ADMIN_DESIGN_SAVED(
            "admin.design.saved",
            "<tag:'PLOTS'> <body><value><design><body> is saved, for plots of <value><plot><body> and roads of <value><road><body>. Write it as a world's design to use it."),
    ADMIN_DESIGN_WORLD_WRITTEN(
            "admin.design.world-written",
            "<tag:'PLOTS'> <body><value><file><body> is written for <value><design><body>, with plots of <value><plot><body> and roads of <value><road><body>. Restart the server to create the world."),
    ADMIN_DESIGN_WORLD_EXISTS(
            "admin.design.world-exists",
            "<etag:'ERROR'> <body><value><file><body> already exists and is left as it is."),
    ADMIN_DESIGN_WORLD_TAKEN(
            "admin.design.world-taken",
            "<etag:'ERROR'> <body>This server already has a world called <value><world><body>, so it is not turned into a plot world."),
    ADMIN_DESIGN_WORLD_FAILED(
            "admin.design.world-failed",
            "<etag:'ERROR'> <body>The world file for <value><design><body> could not be written. The console holds the reason."),
    ADMIN_WORLD_LIST_HEADER("admin.world-list.header", "<h:'Plot worlds'>"),
    ADMIN_WORLD_LIST_LINE(
            "admin.world-list.line",
            "<value><world><body>  plots <value><plot><body>, roads <value><road><body>, <value><claimed><body> claimed"),
    ADMIN_WORLD_LIST_LINE_AHEAD(
            "admin.world-list.line-ahead",
            "<value><world><body>  plots <value><plot><body>, roads <value><road><body>, <value><claimed><body>"
                    + " claimed<dim>, generating ahead"),
    ADMIN_WORLD_LIST_NONE(
            "admin.world-list.none",
            "<dim>No plot world is loaded. A world file that did not read says why in the console."),
    ADMIN_PREGEN_STOPPED(
            "admin.pregen.stopped",
            "<tag:'PLOTS'> <body><value><world><body> generates nothing ahead until you start it or the server restarts."),
    ADMIN_PREGEN_STARTED(
            "admin.pregen.started",
            "<tag:'PLOTS'> <body><value><world><body> generates ahead again, from where it got to."),
    ADMIN_PREGEN_OFF(
            "admin.pregen.off",
            "<etag:'ERROR'> <body><value><world><body> generates nothing ahead. Set pre-generation in its world file."),
    ADMIN_BENCH_ASK_RESET("admin.bench.ask-reset", "<warn>Click again to reset the plot you are standing on."),
    ADMIN_BENCH_ASK_DELETE(
            "admin.bench.ask-delete", "<warn>Click again to take the plot you are standing on back from its owner."),
    ADMIN_BENCH_NOT_PHOTOGRAPHED(
            "admin.bench.not-photographed",
            "<etag:'ERROR'> <body>A picture of the plot could not be taken, so it was not taken back."),
    ADMIN_BENCH_NOT_TAKEN_BACK(
            "admin.bench.not-taken-back", "<etag:'ERROR'> <body>The plot could not be taken back from its owner."),
    ADMIN_BENCH_PHASE_NOT_ENDED("admin.bench.phase-not-ended", "<etag:'ERROR'> <body>That phase could not be ended."),
    ADMIN_BENCH_HANDED_OVER(
            "admin.bench.handed-over",
            "<tag:'PLOTS'> <body><value><plot><body> belongs to <value><who><body> now, with everything on it."),
    ADMIN_BENCH_UNLOCKED(
            "admin.bench.unlocked",
            "<tag:'PLOTS'> <body><value><plot><body> is open again. Put the lock back when you have finished."),
    ADMIN_BENCH_RELOCKED("admin.bench.relocked", "<tag:'PLOTS'> <body><value><plot><body> is locked again."),
    ADMIN_BENCH_NOT_LOCKED(
            "admin.bench.not-locked",
            "<etag:'ERROR'> <body>No contest is holding <value><plot><body>, so there is no lock to lift or put back."),
    ADMIN_RESET_ASK(
            "admin.bench.reset-ask",
            "<warn>This puts the plot you are standing on back as the world made it, whoever owns it, and cannot"
                    + " be undone. Type it again within 15 seconds to go ahead."),
    ADMIN_DELETE_ASK(
            "admin.bench.delete-ask",
            "<warn>This takes the plot you are standing on back from its owner. Type it again within 15 seconds"
                    + " to go ahead."),
    ADMIN_BENCH_REDSTONE_ON(
            "admin.bench.redstone-on", "<tag:'PLOTS'> <body>The redstone on <value><plot><body> runs again."),
    ADMIN_BENCH_REDSTONE_RUNNING(
            "admin.bench.redstone-running",
            "<etag:'ERROR'> <body>The redstone on <value><plot><body> was not switched off."),

    SHOP_USED_ELSEWHERE(
            "shop.used-elsewhere",
            "<tag:'PLOTS'> <body>This is yours now. A <value><kind><body> goes on with its own command."),

    PLOT_GUESTBOOK_HELD_BACK(
            "plot.guestbook.held-back",
            "<etag:'ERROR'> <body>What you wrote was not accepted by this server's own filter."),

    PLOT_WORK_HELD(
            "plot.work.held",
            "<tag:'PLOTS'> <body>The work on <value><plot><body> is waiting for the server to catch up. It carries on by itself."),

    PLOT_BIOME_UNKNOWN(
            "plot.biome.unknown",
            "<etag:'ERROR'> <body>This world has no biome called <value><biome><body>. Try <value>/plot biome list<body>."),
    PLOT_BIOME_LOCKED("plot.biome.locked", "<etag:'ERROR'> <body><value><biome><body> is not one you may set yet."),
    PLOT_BIOME_NOT_ON_THIS_SERVER(
            "plot.biome.not-on-this-server",
            "<etag:'ERROR'> <body>This server does not have the biome behind <value><biome><body>. Tell your staff."),
    PLOT_BIOME_SETTING("plot.biome.setting", "<tag:'PLOTS'> <body>Setting the biome to <value><biome><body>."),
    PLOT_BIOME_DONE("plot.biome.done", "<tag:'PLOTS'> <body>The biome is set. <muted><changed> columns changed."),
    PLOT_BIOME_NONE("plot.biome.none", "<tag:'PLOTS'> <body>This world offers no biomes of its own."),
    PLOT_BIOME_ROW("plot.biome.row", "<body>- <value><biome>"),
    PLOT_BIOME_ROW_LOCKED("plot.biome.row-locked", "<muted>- <biome> (not yours yet)"),

    PLOT_GROUND_UNKNOWN(
            "plot.ground.unknown",
            "<etag:'ERROR'> <body>This world has no ground called <value><pattern><body>. Try <value>/plot ground list<body>."),
    PLOT_GROUND_LOCKED(
            "plot.ground.locked", "<etag:'ERROR'> <body><value><pattern><body> is not one you may dig down to yet."),
    PLOT_GROUND_LAYING(
            "plot.ground.laying",
            "<tag:'PLOTS'> <body>Filling the ground with <value><pattern><body>. A picture was taken first."),
    PLOT_GROUND_DONE("plot.ground.done", "<tag:'PLOTS'> <body>The ground is filled. <muted>Blocks changed: <changed>."),
    PLOT_GROUND_NONE("plot.ground.none", "<tag:'PLOTS'> <body>This world offers no grounds of its own."),
    PLOT_GROUND_ROW("plot.ground.row", "<body>- <value><pattern><body> <muted>(<blocks> in the repeat)"),
    PLOT_GROUND_ROW_LOCKED("plot.ground.row-locked", "<muted>- <pattern> (<blocks> in the repeat, not yours yet)"),

    PLOT_WALL_UNKNOWN(
            "plot.wall.unknown",
            "<etag:'ERROR'> <body>This world has no wall called <value><pattern><body>. Try <value>/plot wall list<body>."),
    PLOT_WALL_LOCKED("plot.wall.locked", "<etag:'ERROR'> <body><value><pattern><body> is not one you may build yet."),
    PLOT_WALL_LAYING("plot.wall.laying", "<tag:'PLOTS'> <body>Building the wall in <value><pattern><body>."),
    PLOT_WALL_DONE("plot.wall.done", "<tag:'PLOTS'> <body>The wall is up. <muted>Blocks changed: <changed>."),
    PLOT_WALL_NONE("plot.wall.none", "<tag:'PLOTS'> <body>This world offers no walls of its own."),
    PLOT_WALL_ROW("plot.wall.row", "<body>- <value><pattern><body> <muted>(<blocks> in the repeat)"),
    PLOT_WALL_ROW_LOCKED("plot.wall.row-locked", "<muted>- <pattern> (<blocks> in the repeat, not yours yet)"),

    PLOT_BORDER_UNKNOWN(
            "plot.border.unknown",
            "<etag:'ERROR'> <body>This world has no border called <value><pattern><body>. Try <value>/plot border list<body>."),
    PLOT_BORDER_LOCKED("plot.border.locked", "<etag:'ERROR'> <body><value><pattern><body> is not one you may lay yet."),
    PLOT_BORDER_LAYING("plot.border.laying", "<tag:'PLOTS'> <body>Laying the border in <value><pattern><body>."),
    PLOT_BORDER_DONE("plot.border.done", "<tag:'PLOTS'> <body>The border is down. <muted>Blocks changed: <changed>."),
    PLOT_BORDER_NONE("plot.border.none", "<tag:'PLOTS'> <body>This world offers no borders of its own."),
    PLOT_BORDER_ROW("plot.border.row", "<body>- <value><pattern><body> <muted>(<blocks> in the repeat)"),
    PLOT_BORDER_ROW_LOCKED("plot.border.row-locked", "<muted>- <pattern> (<blocks> in the repeat, not yours yet)"),

    PLOT_FLOOR_UNKNOWN(
            "plot.floor.unknown",
            "<etag:'ERROR'> <body>This world has no floor called <value><pattern><body>. Try <value>/plot floor list<body>."),
    PLOT_FLOOR_LOCKED("plot.floor.locked", "<etag:'ERROR'> <body><value><pattern><body> is not one you may lay yet."),
    PLOT_FLOOR_LAYING("plot.floor.laying", "<tag:'PLOTS'> <body>Laying <value><pattern><body>."),
    PLOT_FLOOR_DONE("plot.floor.done", "<tag:'PLOTS'> <body>The floor is down. <muted>Blocks changed: <changed>."),
    PLOT_FLOOR_NONE("plot.floor.none", "<tag:'PLOTS'> <body>This world offers no floors of its own."),
    PLOT_FLOOR_ROW("plot.floor.row", "<body>- <value><pattern><body> <muted>(<blocks> in the repeat)"),
    PLOT_FLOOR_ROW_LOCKED("plot.floor.row-locked", "<muted>- <pattern> (<blocks> in the repeat, not yours yet)"),
    PLOT_RESET_ASK(
            "plot.reset.ask",
            "<warn>This takes everything on this plot down and cannot be undone. Type <value><command><warn> again within 15 seconds to go ahead."),
    PLOT_RESET_STARTED(
            "plot.reset.started", "<tag:'PLOTS'> <body>Putting <value><plot><body> back. This takes a moment."),
    PLOT_RESET_DONE(
            "plot.reset.done",
            "<tag:'PLOTS'> <body><value><plot><body> is back as it was. <muted>Blocks changed: <changed>."),
    PLOT_RESET_FAILED(
            "plot.reset.failed", "<etag:'ERROR'> <body>The work stopped early. The console holds the reason."),
    PLOT_BUSY("plot.busy", "<etag:'ERROR'> <body>This plot is already being worked on. Wait for it to finish."),

    MENU_MISSING("menu.missing", "<etag:'ERROR'> <body>The window <value><menu><body> has no file."),
    MENU_GO_THERE_FIRST(
            "menu.go-there-first",
            "<etag:'ERROR'> <body>Go to <value><plot><body> first. These buttons work on the plot you stand on."),
    MENU_HALL_GROUND_GONE(
            "menu.hall.ground-gone",
            "<etag:'ERROR'> <body>That ground is not a plot any more. The build is kept, the plot is not."),
    MENU_TITLE_PANEL("menu.panel.title", "This plot"),
    MENU_LORE_DESCRIPTION("menu.lore.description", "Description"),
    MENU_LORE_DETAILS("menu.lore.details", "Details"),

    MENU_PANEL_INFO_TITLE("menu.panel.info.title", "<value><plot_title>"),
    MENU_PANEL_INFO_WHERE_LABEL("menu.panel.info.where.label", "Where"),
    MENU_PANEL_INFO_WHERE_VALUE("menu.panel.info.where.value", "<value><plot_id>"),
    MENU_PANEL_INFO_CRUMB("menu.panel.info.crumb", "This plot"),
    MENU_PANEL_INFO_OWNER_LABEL("menu.panel.info.owner.label", "Owner"),
    MENU_PANEL_INFO_OWNER_VALUE("menu.panel.info.owner.value", "<value><plot_owner>"),
    MENU_PANEL_INFO_NAME_LABEL("menu.panel.info.name.label", "Name"),
    MENU_PANEL_INFO_NAME_VALUE("menu.panel.info.name.value", "<value><plot_name>"),
    MENU_PANEL_INFO_MEMBERS_LABEL("menu.panel.info.members.label", "Members"),
    MENU_PANEL_INFO_MEMBERS_VALUE("menu.panel.info.members.value", "<value><plot_members>"),
    MENU_PANEL_INFO_BANNED_LABEL("menu.panel.info.banned.label", "Banned"),
    MENU_PANEL_INFO_BANNED_VALUE("menu.panel.info.banned.value", "<value><plot_banned>"),
    MENU_PANEL_FLAGS_TITLE("menu.panel.flags.title", "Flags"),
    MENU_PANEL_FLAGS_CRUMB("menu.panel.flags.crumb", "What may happen here"),
    MENU_PANEL_FLAGS_DESCRIPTION("menu.panel.flags.description", "Read every switch on this plot."),
    MENU_PANEL_FLAGS_ACTION("menu.panel.flags.action", "<cta>Click<subtext> to read them"),
    MENU_PANEL_SNAPSHOT_TITLE("menu.panel.snapshot.title", "Pictures"),
    MENU_PANEL_SNAPSHOT_CRUMB("menu.panel.snapshot.crumb", "Take one, or put one back"),
    MENU_PANEL_SNAPSHOT_DESCRIPTION(
            "menu.panel.snapshot.description",
            "Every picture of this plot and when it was taken. Click one to put it back."),
    MENU_PANEL_SNAPSHOT_ACTION("menu.panel.snapshot.action", "<cta>Click<subtext> to see them"),
    MENU_PANEL_RESET_TITLE("menu.panel.reset.title", "Put it back"),
    MENU_PANEL_RESET_CRUMB("menu.panel.reset.crumb", "Everything comes down"),
    MENU_PANEL_RESET_DESCRIPTION("menu.panel.reset.description", "Take the whole plot back to how it was made."),
    MENU_PANEL_RESET_ACTION("menu.panel.reset.action", "<cta>Click<subtext> to reset it"),
    MENU_PANEL_RESET_CONFIRM("menu.panel.reset-confirm", "Reset this plot?"),
    MENU_TITLE_PICTURES("menu.pictures.title", "Pictures"),
    MENU_PICTURES_ROW_TAKEN_TITLE("menu.pictures.row.taken.title", "<value><picture_when>"),
    MENU_PICTURES_ROW_TAKEN_CRUMB("menu.pictures.row.taken.crumb", "Taken by you"),
    MENU_PICTURES_ROW_TAKEN_SIZE_LABEL("menu.pictures.row.taken.size.label", "Size"),
    MENU_PICTURES_ROW_TAKEN_SIZE_VALUE("menu.pictures.row.taken.size.value", "<value><picture_size>"),
    MENU_PICTURES_ROW_TAKEN_ACTION("menu.pictures.row.taken.action", "<cta>Click<subtext> to put this one back"),
    MENU_PICTURES_ROW_SCHEDULED_TITLE("menu.pictures.row.scheduled.title", "<value><picture_when>"),
    MENU_PICTURES_ROW_SCHEDULED_CRUMB("menu.pictures.row.scheduled.crumb", "Taken on the timer"),
    MENU_PICTURES_ROW_SCHEDULED_SIZE_LABEL("menu.pictures.row.scheduled.size.label", "Size"),
    MENU_PICTURES_ROW_SCHEDULED_SIZE_VALUE("menu.pictures.row.scheduled.size.value", "<value><picture_size>"),
    MENU_PICTURES_ROW_SCHEDULED_ACTION(
            "menu.pictures.row.scheduled.action", "<cta>Click<subtext> to put this one back"),
    MENU_PICTURES_ROW_FORCED_TITLE("menu.pictures.row.forced.title", "<value><picture_when>"),
    MENU_PICTURES_ROW_FORCED_CRUMB("menu.pictures.row.forced.crumb", "Taken before the plot was changed"),
    MENU_PICTURES_ROW_FORCED_SIZE_LABEL("menu.pictures.row.forced.size.label", "Size"),
    MENU_PICTURES_ROW_FORCED_SIZE_VALUE("menu.pictures.row.forced.size.value", "<value><picture_size>"),
    MENU_PICTURES_ROW_FORCED_ACTION("menu.pictures.row.forced.action", "<cta>Click<subtext> to put this one back"),
    MENU_PICTURES_EMPTY_TITLE("menu.pictures.empty.title", "No pictures yet"),
    MENU_PICTURES_EMPTY_CRUMB("menu.pictures.empty.crumb", "Take the first"),
    MENU_PICTURES_EMPTY_DESCRIPTION(
            "menu.pictures.empty.description", "A picture remembers how this plot looks, so a mistake can be undone."),
    MENU_PICTURES_TAKE_TITLE("menu.pictures.take.title", "Take a picture"),
    MENU_PICTURES_TAKE_CRUMB("menu.pictures.take.crumb", "So a mistake is not a disaster"),
    MENU_PICTURES_TAKE_DESCRIPTION("menu.pictures.take.description", "Remember how this plot looks right now."),
    MENU_PICTURES_TAKE_ACTION("menu.pictures.take.action", "<cta>Click<subtext> to take one"),
    MENU_PICTURES_RESTORE_CONFIRM("menu.pictures.restore-confirm", "Put this picture back?"),
    MENU_PANEL_CLAIM_TITLE("menu.panel.claim.title", "Claim it"),
    MENU_PANEL_CLAIM_CRUMB("menu.panel.claim.crumb", "Nobody owns this plot"),
    MENU_PANEL_CLAIM_DESCRIPTION("menu.panel.claim.description", "Make this plot yours."),
    MENU_PANEL_CLAIM_ACTION("menu.panel.claim.action", "<cta>Click<subtext> to claim it"),
    MENU_PANEL_PRICE_TITLE("menu.panel.price.title", "What it costs"),
    MENU_PANEL_PRICE_CRUMB("menu.panel.price.crumb", "Before you claim"),
    MENU_PANEL_PRICE_DESCRIPTION("menu.panel.price.description", "Read what your next plot costs you."),
    MENU_PANEL_PRICE_ACTION("menu.panel.price.action", "<cta>Click<subtext> to read it"),
    MENU_PANEL_LOOKS_TITLE("menu.panel.looks.title", "Looks"),
    MENU_PANEL_LOOKS_CRUMB("menu.panel.looks.crumb", "Floor, wall, biome"),
    MENU_PANEL_LOOKS_DESCRIPTION(
            "menu.panel.looks.description", "Pick the floor, the wall, the border, the ground, the biome or a layout."),
    MENU_PANEL_LOOKS_ACTION("menu.panel.looks.action", "<cta>Click<subtext> to choose"),
    MENU_PANEL_SETTINGS_TITLE("menu.panel.settings.title", "Settings"),
    MENU_PANEL_SETTINGS_CRUMB("menu.panel.settings.crumb", "Name, visitors, gallery"),
    MENU_PANEL_SETTINGS_DESCRIPTION(
            "menu.panel.settings.description",
            "Name this plot, say who may come, hide it from the gallery, tag it, or let others build a while."),
    MENU_PANEL_SETTINGS_ACTION("menu.panel.settings.action", "<cta>Click<subtext> to change them"),
    MENU_PANEL_VISITOR_TITLE("menu.panel.visitor.title", "Visit"),
    MENU_PANEL_VISITOR_CRUMB("menu.panel.visitor.crumb", "Somebody else's build"),
    MENU_PANEL_VISITOR_DESCRIPTION(
            "menu.panel.visitor.description",
            "Rate this plot, tip its builder, sign the guestbook, follow them, or report it."),
    MENU_PANEL_VISITOR_ACTION("menu.panel.visitor.action", "<cta>Click<subtext> to see what you can do"),
    MENU_PANEL_LAND_TITLE("menu.panel.land.title", "Land"),
    MENU_PANEL_LAND_CRUMB("menu.panel.land.crumb", "Merge, sell, rent, take down"),
    MENU_PANEL_LAND_DESCRIPTION(
            "menu.panel.land.description",
            "Hold plots together, sell or rent this one, sponsor it, or clear, reset or give it back."),
    MENU_PANEL_LAND_ACTION("menu.panel.land.action", "<cta>Click<subtext> to open"),
    MENU_PANEL_OUTLINE_TITLE("menu.panel.outline.title", "Outline"),
    MENU_PANEL_OUTLINE_CRUMB("menu.panel.outline.crumb", "Where this plot ends"),
    MENU_PANEL_OUTLINE_DESCRIPTION("menu.panel.outline.description", "Show the edge of this plot for a moment."),
    MENU_PANEL_OUTLINE_ACTION("menu.panel.outline.action", "<cta>Click<subtext> to show it"),
    MENU_PANEL_CHAT_TITLE("menu.panel.chat.title", "Plot chat"),
    MENU_PANEL_CHAT_CRUMB("menu.panel.chat.crumb", "Talk to who is here"),
    MENU_PANEL_CHAT_DESCRIPTION(
            "menu.panel.chat.description", "Talk only to the people standing in this plot, or back to everybody."),
    MENU_PANEL_CHAT_ACTION("menu.panel.chat.action", "<cta>Click<subtext> to switch it"),
    MENU_PANEL_GUESTBOOK_TITLE("menu.panel.guestbook.title", "Guestbook"),
    MENU_PANEL_GUESTBOOK_CRUMB("menu.panel.guestbook.crumb", "What visitors wrote"),
    MENU_PANEL_GUESTBOOK_DESCRIPTION("menu.panel.guestbook.description", "Read the lines visitors left here."),
    MENU_PANEL_GUESTBOOK_ACTION("menu.panel.guestbook.action", "<cta>Click<subtext> to read it"),
    MENU_PANEL_TIPS_TITLE("menu.panel.tips.title", "Tips"),
    MENU_PANEL_TIPS_CRUMB("menu.panel.tips.crumb", "What it has been given"),
    MENU_PANEL_TIPS_DESCRIPTION("menu.panel.tips.description", "Read what visitors have tipped this plot."),
    MENU_PANEL_TIPS_ACTION("menu.panel.tips.action", "<cta>Click<subtext> to read them"),
    MENU_PANEL_MINE_TITLE("menu.panel.mine.title", "My plots"),
    MENU_PANEL_MINE_CRUMB("menu.panel.mine.crumb", "Wherever they are"),
    MENU_PANEL_MINE_DESCRIPTION("menu.panel.mine.description", "Every plot you own. Go to one, or open its panel."),
    MENU_PANEL_MINE_ACTION("menu.panel.mine.action", "<cta>Click<subtext> to see them"),
    MENU_PANEL_HUB_TITLE("menu.panel.hub.title", "Everything else"),
    MENU_PANEL_HUB_CRUMB("menu.panel.hub.crumb", "Gallery, boards, contests"),
    MENU_PANEL_HUB_DESCRIPTION(
            "menu.panel.hub.description", "The gallery, the boards, the contests, the market and your own plots."),
    MENU_PANEL_HUB_ACTION("menu.panel.hub.action", "<cta>Click<subtext> to open"),
    MENU_HUB_TITLE("menu.hub.title", "Plots"),
    MENU_HUB_AUTO_TITLE("menu.hub.auto.title", "Get a plot"),
    MENU_HUB_AUTO_CRUMB("menu.hub.auto.crumb", "The nearest free one"),
    MENU_HUB_AUTO_DESCRIPTION("menu.hub.auto.description", "Claim the nearest free plot and go to it."),
    MENU_HUB_AUTO_ACTION("menu.hub.auto.action", "<cta>Click<subtext> to claim one"),
    MENU_HUB_MINE_TITLE("menu.hub.mine.title", "My plots"),
    MENU_HUB_MINE_CRUMB("menu.hub.mine.crumb", "Wherever they are"),
    MENU_HUB_MINE_DESCRIPTION("menu.hub.mine.description", "Every plot you own. Go to one, or open its panel."),
    MENU_HUB_MINE_ACTION("menu.hub.mine.action", "<cta>Click<subtext> to see them"),
    MENU_HUB_SLOTS_TITLE("menu.hub.slots.title", "Room"),
    MENU_HUB_SLOTS_CRUMB("menu.hub.slots.crumb", "How many plots you may hold"),
    MENU_HUB_SLOTS_DESCRIPTION(
            "menu.hub.slots.description", "Read how many plots you may own. A right click buys room for one more."),
    MENU_HUB_SLOTS_ACTION("menu.hub.slots.action", "<cta>Click<subtext> to read<br><cta>Right click<subtext> to buy"),
    MENU_HUB_SLOTS_CONFIRM("menu.hub.slots-confirm", "Buy room for one more plot?"),
    MENU_HUB_GALLERY_TITLE("menu.hub.gallery.title", "Gallery"),
    MENU_HUB_GALLERY_CRUMB("menu.hub.gallery.crumb", "Everybody's builds"),
    MENU_HUB_GALLERY_DESCRIPTION("menu.hub.gallery.description", "Walk through the best builds on the server."),
    MENU_HUB_GALLERY_ACTION("menu.hub.gallery.action", "<cta>Click<subtext> to open it"),
    MENU_HUB_RANDOM_TITLE("menu.hub.random.title", "Surprise me"),
    MENU_HUB_RANDOM_CRUMB("menu.hub.random.crumb", "A plot you have not seen"),
    MENU_HUB_RANDOM_DESCRIPTION("menu.hub.random.description", "Go to a plot nobody sent you to."),
    MENU_HUB_RANDOM_ACTION("menu.hub.random.action", "<cta>Click<subtext> to go"),
    MENU_HUB_VISIT_TITLE("menu.hub.visit.title", "Visit"),
    MENU_HUB_VISIT_CRUMB("menu.hub.visit.crumb", "A player or a plot"),
    MENU_HUB_VISIT_DESCRIPTION(
            "menu.hub.visit.description", "Go to somebody's plot by their name, or to a plot by its name or its id."),
    MENU_HUB_VISIT_ACTION("menu.hub.visit.action", "<cta>Click<subtext> and type where"),
    MENU_HUB_VISIT_PROMPT("menu.hub.visit-prompt", "Who or where?"),
    MENU_HUB_BOARDS_TITLE("menu.hub.boards.title", "Boards"),
    MENU_HUB_BOARDS_CRUMB("menu.hub.boards.crumb", "Who leads"),
    MENU_HUB_BOARDS_DESCRIPTION(
            "menu.hub.boards.description", "The best rated, the most visited and the most tipped plots."),
    MENU_HUB_BOARDS_ACTION("menu.hub.boards.action", "<cta>Click<subtext> to read them"),
    MENU_HUB_CONTESTS_TITLE("menu.hub.contests.title", "Contests"),
    MENU_HUB_CONTESTS_CRUMB("menu.hub.contests.crumb", "Build to win"),
    MENU_HUB_CONTESTS_DESCRIPTION("menu.hub.contests.description", "Every contest and the phase it is in."),
    MENU_HUB_CONTESTS_ACTION("menu.hub.contests.action", "<cta>Click<subtext> to see them"),
    MENU_HUB_HALL_TITLE("menu.hub.hall.title", "Hall of fame"),
    MENU_HUB_HALL_CRUMB("menu.hub.hall.crumb", "The builds contests kept"),
    MENU_HUB_HALL_DESCRIPTION("menu.hub.hall.description", "Every build a contest has kept so far, with its place."),
    MENU_HUB_HALL_ACTION("menu.hub.hall.action", "<cta>Click<subtext> to walk it"),
    MENU_HUB_SESSIONS_TITLE("menu.hub.sessions.title", "Sessions"),
    MENU_HUB_SESSIONS_CRUMB("menu.hub.sessions.crumb", "Build with others"),
    MENU_HUB_SESSIONS_DESCRIPTION(
            "menu.hub.sessions.description", "The building sessions open right now, which you can join."),
    MENU_HUB_SESSIONS_ACTION("menu.hub.sessions.action", "<cta>Click<subtext> to see them"),
    MENU_HUB_MARKET_TITLE("menu.hub.market.title", "Market"),
    MENU_HUB_MARKET_CRUMB("menu.hub.market.crumb", "Plots for sale and to rent"),
    MENU_HUB_MARKET_DESCRIPTION(
            "menu.hub.market.description", "See the plots for sale and to rent, and go to one or take it."),
    MENU_HUB_MARKET_ACTION("menu.hub.market.action", "<cta>Click<subtext> to see them"),
    MENU_HUB_RENTING_TITLE("menu.hub.renting.title", "My rents"),
    MENU_HUB_RENTING_CRUMB("menu.hub.renting.crumb", "What you rent and rent out"),
    MENU_HUB_RENTING_DESCRIPTION("menu.hub.renting.description", "Read the plots you rent, and the ones you rent out."),
    MENU_HUB_RENTING_ACTION("menu.hub.renting.action", "<cta>Click<subtext> to read them"),
    MENU_HUB_FOLLOWING_TITLE("menu.hub.following.title", "Following"),
    MENU_HUB_FOLLOWING_CRUMB("menu.hub.following.crumb", "The builders you follow"),
    MENU_HUB_FOLLOWING_DESCRIPTION(
            "menu.hub.following.description", "Read who you follow. A right click follows somebody new."),
    MENU_HUB_FOLLOWING_ACTION(
            "menu.hub.following.action", "<cta>Click<subtext> to read<br><cta>Right click<subtext> to follow"),
    MENU_HUB_FOLLOW_PROMPT("menu.hub.follow-prompt", "Whose builds?"),
    MENU_HUB_OWNED_TITLE("menu.hub.owned.title", "Bought"),
    MENU_HUB_OWNED_CRUMB("menu.hub.owned.crumb", "What the shop sold you"),
    MENU_HUB_OWNED_DESCRIPTION("menu.hub.owned.description", "Read everything you have bought from the shop."),
    MENU_HUB_OWNED_ACTION("menu.hub.owned.action", "<cta>Click<subtext> to read it"),
    MENU_HUB_LANGUAGE_TITLE("menu.hub.language.title", "Language"),
    MENU_HUB_LANGUAGE_CRUMB("menu.hub.language.crumb", "What you read this in"),
    MENU_HUB_LANGUAGE_DESCRIPTION("menu.hub.language.description", "Choose the language this plugin speaks to you in."),
    MENU_HUB_LANGUAGE_ACTION("menu.hub.language.action", "<cta>Click<subtext> to choose"),
    MENU_LOOKS_TITLE("menu.looks.title", "Looks"),
    MENU_LOOKS_FLOOR_TITLE("menu.looks.floor.title", "Floor"),
    MENU_LOOKS_FLOOR_CRUMB("menu.looks.floor.crumb", "What you walk on"),
    MENU_LOOKS_FLOOR_DESCRIPTION("menu.looks.floor.description", "Lay one of the floors this world offers."),
    MENU_LOOKS_FLOOR_ACTION("menu.looks.floor.action", "<cta>Click<subtext> to choose"),
    MENU_LOOKS_WALL_TITLE("menu.looks.wall.title", "Wall"),
    MENU_LOOKS_WALL_CRUMB("menu.looks.wall.crumb", "The ring around the plot"),
    MENU_LOOKS_WALL_DESCRIPTION(
            "menu.looks.wall.description", "Build the wall in one of the patterns this world offers."),
    MENU_LOOKS_WALL_ACTION("menu.looks.wall.action", "<cta>Click<subtext> to choose"),
    MENU_LOOKS_BORDER_TITLE("menu.looks.border.title", "Border"),
    MENU_LOOKS_BORDER_CRUMB("menu.looks.border.crumb", "The top of the wall"),
    MENU_LOOKS_BORDER_DESCRIPTION(
            "menu.looks.border.description", "Lay a border on the wall, which is what the road sees."),
    MENU_LOOKS_BORDER_ACTION("menu.looks.border.action", "<cta>Click<subtext> to choose"),
    MENU_LOOKS_GROUND_TITLE("menu.looks.ground.title", "Ground"),
    MENU_LOOKS_GROUND_CRUMB("menu.looks.ground.crumb", "Under the floor"),
    MENU_LOOKS_GROUND_DESCRIPTION(
            "menu.looks.ground.description", "Change everything under the floor. A picture is taken first."),
    MENU_LOOKS_GROUND_ACTION("menu.looks.ground.action", "<cta>Click<subtext> to choose"),
    MENU_LOOKS_BIOME_TITLE("menu.looks.biome.title", "Biome"),
    MENU_LOOKS_BIOME_CRUMB("menu.looks.biome.crumb", "The air over it"),
    MENU_LOOKS_BIOME_DESCRIPTION(
            "menu.looks.biome.description", "Set the biome, which colours the grass, the leaves and the water."),
    MENU_LOOKS_BIOME_ACTION("menu.looks.biome.action", "<cta>Click<subtext> to choose"),
    MENU_LOOKS_TEMPLATE_TITLE("menu.looks.template.title", "Layout"),
    MENU_LOOKS_TEMPLATE_CRUMB("menu.looks.template.crumb", "Start from a kept build"),
    MENU_LOOKS_TEMPLATE_DESCRIPTION(
            "menu.looks.template.description", "Lay one of the layouts the server keeps over this plot."),
    MENU_LOOKS_TEMPLATE_ACTION("menu.looks.template.action", "<cta>Click<subtext> to choose"),
    MENU_LOOKS_TEMPLATE_SAVE_TITLE("menu.looks.template-save.title", "Keep as a layout"),
    MENU_LOOKS_TEMPLATE_SAVE_CRUMB("menu.looks.template-save.crumb", "For later"),
    MENU_LOOKS_TEMPLATE_SAVE_DESCRIPTION(
            "menu.looks.template-save.description", "Keep this plot as a layout, under a name you type."),
    MENU_LOOKS_TEMPLATE_SAVE_ACTION("menu.looks.template-save.action", "<cta>Click<subtext> and type a name"),
    MENU_LOOKS_TEMPLATE_PROMPT("menu.looks.template-prompt", "Name the layout"),
    MENU_SETTINGS_TITLE("menu.settings.title", "Settings"),
    MENU_SETTINGS_NAME_TITLE("menu.settings.name.title", "Name"),
    MENU_SETTINGS_NAME_CRUMB("menu.settings.name.crumb", "What it is called"),
    MENU_SETTINGS_NAME_DESCRIPTION("menu.settings.name.description", "Write a name on this plot."),
    MENU_SETTINGS_NAME_NAME_LABEL("menu.settings.name.name.label", "Name"),
    MENU_SETTINGS_NAME_NAME_VALUE("menu.settings.name.name.value", "<value><plot_name>"),
    MENU_SETTINGS_NAME_ACTION("menu.settings.name.action", "<cta>Click<subtext> and type a name"),
    MENU_SETTINGS_NAME_PROMPT("menu.settings.name-prompt", "Name this plot"),
    MENU_SETTINGS_VISITING_OPEN_TITLE("menu.settings.visiting-open.title", "Open to everybody"),
    MENU_SETTINGS_VISITING_OPEN_CRUMB("menu.settings.visiting-open.crumb", "Who may come"),
    MENU_SETTINGS_VISITING_OPEN_DESCRIPTION("menu.settings.visiting-open.description", "Anybody may visit this plot."),
    MENU_SETTINGS_VISITING_OPEN_ACTION(
            "menu.settings.visiting-open.action", "<cta>Click<subtext> to let only your builders in"),
    MENU_SETTINGS_VISITING_TRUSTED_TITLE("menu.settings.visiting-trusted.title", "Open to your builders"),
    MENU_SETTINGS_VISITING_TRUSTED_CRUMB("menu.settings.visiting-trusted.crumb", "Who may come"),
    MENU_SETTINGS_VISITING_TRUSTED_DESCRIPTION(
            "menu.settings.visiting-trusted.description", "Only the people who build here may come in."),
    MENU_SETTINGS_VISITING_TRUSTED_ACTION("menu.settings.visiting-trusted.action", "<cta>Click<subtext> to close it"),
    MENU_SETTINGS_VISITING_CLOSED_TITLE("menu.settings.visiting-closed.title", "Closed"),
    MENU_SETTINGS_VISITING_CLOSED_CRUMB("menu.settings.visiting-closed.crumb", "Who may come"),
    MENU_SETTINGS_VISITING_CLOSED_DESCRIPTION(
            "menu.settings.visiting-closed.description", "Nobody may come in but you."),
    MENU_SETTINGS_VISITING_CLOSED_ACTION(
            "menu.settings.visiting-closed.action", "<cta>Click<subtext> to open it to everybody"),
    MENU_SETTINGS_SHOWN_TITLE("menu.settings.shown.title", "In the gallery"),
    MENU_SETTINGS_SHOWN_CRUMB("menu.settings.shown.crumb", "Everybody can find it"),
    MENU_SETTINGS_SHOWN_DESCRIPTION("menu.settings.shown.description", "The gallery and the boards show this plot."),
    MENU_SETTINGS_SHOWN_ACTION("menu.settings.shown.action", "<cta>Click<subtext> to hide it"),
    MENU_SETTINGS_HIDDEN_TITLE("menu.settings.hidden.title", "Hidden"),
    MENU_SETTINGS_HIDDEN_CRUMB("menu.settings.hidden.crumb", "Out of the gallery"),
    MENU_SETTINGS_HIDDEN_DESCRIPTION(
            "menu.settings.hidden.description", "The gallery and the boards leave this plot out."),
    MENU_SETTINGS_HIDDEN_ACTION("menu.settings.hidden.action", "<cta>Click<subtext> to show it"),
    MENU_SETTINGS_TAGS_TITLE("menu.settings.tags.title", "Tags"),
    MENU_SETTINGS_TAGS_CRUMB("menu.settings.tags.crumb", "Words it is found by"),
    MENU_SETTINGS_TAGS_DESCRIPTION("menu.settings.tags.description", "Put a word on this plot, or take one off."),
    MENU_SETTINGS_TAGS_TAGS_LABEL("menu.settings.tags.tags.label", "Tags"),
    MENU_SETTINGS_TAGS_TAGS_VALUE("menu.settings.tags.tags.value", "<value><plot_tags>"),
    MENU_SETTINGS_TAGS_ACTION(
            "menu.settings.tags.action", "<cta>Click<subtext> to type one<br><cta>Right click<subtext> to read them"),
    MENU_SETTINGS_TAG_PROMPT("menu.settings.tag-prompt", "Which word?"),
    MENU_SETTINGS_SESSION_TITLE("menu.settings.session.title", "Building session"),
    MENU_SETTINGS_SESSION_CRUMB("menu.settings.session.crumb", "Let others build a while"),
    MENU_SETTINGS_SESSION_DESCRIPTION(
            "menu.settings.session.description",
            "Let anybody build here for some minutes, without trusting them. A right click closes it."),
    MENU_SETTINGS_SESSION_ACTION("menu.settings.session.action", "<cta>Click<subtext> and type the minutes"),
    MENU_SETTINGS_SESSION_PROMPT("menu.settings.session-prompt", "How many minutes?"),
    MENU_LAND_MERGE_NORTH_TITLE("menu.land.merge-north.title", "Merge north"),
    MENU_LAND_MERGE_NORTH_CRUMB("menu.land.merge-north.crumb", "Hold two as one"),
    MENU_LAND_MERGE_NORTH_DESCRIPTION(
            "menu.land.merge-north.description", "Join this plot with the one to the north. Both must be yours."),
    MENU_LAND_MERGE_NORTH_ACTION("menu.land.merge-north.action", "<cta>Click<subtext> to merge"),
    MENU_LAND_MERGE_EAST_TITLE("menu.land.merge-east.title", "Merge east"),
    MENU_LAND_MERGE_EAST_CRUMB("menu.land.merge-east.crumb", "Hold two as one"),
    MENU_LAND_MERGE_EAST_DESCRIPTION(
            "menu.land.merge-east.description", "Join this plot with the one to the east. Both must be yours."),
    MENU_LAND_MERGE_EAST_ACTION("menu.land.merge-east.action", "<cta>Click<subtext> to merge"),
    MENU_LAND_MERGE_SOUTH_TITLE("menu.land.merge-south.title", "Merge south"),
    MENU_LAND_MERGE_SOUTH_CRUMB("menu.land.merge-south.crumb", "Hold two as one"),
    MENU_LAND_MERGE_SOUTH_DESCRIPTION(
            "menu.land.merge-south.description", "Join this plot with the one to the south. Both must be yours."),
    MENU_LAND_MERGE_SOUTH_ACTION("menu.land.merge-south.action", "<cta>Click<subtext> to merge"),
    MENU_LAND_MERGE_WEST_TITLE("menu.land.merge-west.title", "Merge west"),
    MENU_LAND_MERGE_WEST_CRUMB("menu.land.merge-west.crumb", "Hold two as one"),
    MENU_LAND_MERGE_WEST_DESCRIPTION(
            "menu.land.merge-west.description", "Join this plot with the one to the west. Both must be yours."),
    MENU_LAND_MERGE_WEST_ACTION("menu.land.merge-west.action", "<cta>Click<subtext> to merge"),
    MENU_LAND_TITLE("menu.land.title", "Land"),
    MENU_LAND_UNMERGE_TITLE("menu.land.unmerge.title", "Split"),
    MENU_LAND_UNMERGE_CRUMB("menu.land.unmerge.crumb", "Back into plots"),
    MENU_LAND_UNMERGE_DESCRIPTION(
            "menu.land.unmerge.description", "Split this build back into its plots. What is built stays."),
    MENU_LAND_UNMERGE_ACTION("menu.land.unmerge.action", "<cta>Click<subtext> to split it"),
    MENU_LAND_UNMERGE_CONFIRM("menu.land.unmerge-confirm", "Split this build into its plots?"),
    MENU_LAND_SELL_TITLE("menu.land.sell.title", "Sell"),
    MENU_LAND_SELL_CRUMB("menu.land.sell.crumb", "Put it on the market"),
    MENU_LAND_SELL_DESCRIPTION(
            "menu.land.sell.description", "Put this plot up for sale at a price you type. A right click takes it off."),
    MENU_LAND_SELL_ACTION("menu.land.sell.action", "<cta>Click<subtext> to sell<br><cta>Right click<subtext> to stop"),
    MENU_LAND_SELL_PROMPT("menu.land.sell-prompt", "What price?"),
    MENU_LAND_RENT_TITLE("menu.land.rent.title", "Rent out"),
    MENU_LAND_RENT_CRUMB("menu.land.rent.crumb", "Let somebody build here for a time"),
    MENU_LAND_RENT_DESCRIPTION(
            "menu.land.rent.description", "Put this plot up to rent at a price you type. A right click takes it off."),
    MENU_LAND_RENT_ACTION(
            "menu.land.rent.action", "<cta>Click<subtext> to rent out<br><cta>Right click<subtext> to stop"),
    MENU_LAND_RENT_PROMPT("menu.land.rent-prompt", "What price?"),
    MENU_LAND_SPONSOR_TITLE("menu.land.sponsor.title", "Sponsor"),
    MENU_LAND_SPONSOR_CRUMB("menu.land.sponsor.crumb", "A place in the gallery's front row"),
    MENU_LAND_SPONSOR_DESCRIPTION(
            "menu.land.sponsor.description", "Read what a sponsored place costs. A right click buys one."),
    MENU_LAND_SPONSOR_ACTION(
            "menu.land.sponsor.action", "<cta>Click<subtext> to read<br><cta>Right click<subtext> to buy"),
    MENU_LAND_SPONSOR_CONFIRM("menu.land.sponsor-confirm", "Pay for a sponsored place?"),
    MENU_LAND_CLEAR_TITLE("menu.land.clear.title", "Clear"),
    MENU_LAND_CLEAR_CRUMB("menu.land.clear.crumb", "Keep the ground"),
    MENU_LAND_CLEAR_DESCRIPTION(
            "menu.land.clear.description",
            "Take down everything built here and keep the floor. A picture is taken first."),
    MENU_LAND_CLEAR_ACTION("menu.land.clear.action", "<cta>Click<subtext> to clear it"),
    MENU_LAND_CLEAR_CONFIRM("menu.land.clear-confirm", "Take down this build?"),
    MENU_LAND_ABANDON_TITLE("menu.land.abandon.title", "Give it back"),
    MENU_LAND_ABANDON_CRUMB("menu.land.abandon.crumb", "It stops being yours"),
    MENU_LAND_ABANDON_DESCRIPTION(
            "menu.land.abandon.description", "Give this plot back. Its ratings, guestbook and history go with it."),
    MENU_LAND_ABANDON_ACTION("menu.land.abandon.action", "<cta>Click<subtext> to give it back"),
    MENU_LAND_ABANDON_CONFIRM("menu.land.abandon-confirm", "Give this plot back for good?"),
    MENU_VISITOR_RATE_1_TITLE("menu.visitor.rate-1.title", "★"),
    MENU_VISITOR_RATE_1_CRUMB("menu.visitor.rate-1.crumb", "One star"),
    MENU_VISITOR_RATE_1_DESCRIPTION(
            "menu.visitor.rate-1.description", "One rating per player. Rate again later to change it."),
    MENU_VISITOR_RATE_1_ACTION("menu.visitor.rate-1.action", "<cta>Click<subtext> to give one star"),
    MENU_VISITOR_RATE_2_TITLE("menu.visitor.rate-2.title", "★★"),
    MENU_VISITOR_RATE_2_CRUMB("menu.visitor.rate-2.crumb", "Two stars"),
    MENU_VISITOR_RATE_2_DESCRIPTION(
            "menu.visitor.rate-2.description", "One rating per player. Rate again later to change it."),
    MENU_VISITOR_RATE_2_ACTION("menu.visitor.rate-2.action", "<cta>Click<subtext> to give two stars"),
    MENU_VISITOR_RATE_3_TITLE("menu.visitor.rate-3.title", "★★★"),
    MENU_VISITOR_RATE_3_CRUMB("menu.visitor.rate-3.crumb", "Three stars"),
    MENU_VISITOR_RATE_3_DESCRIPTION(
            "menu.visitor.rate-3.description", "One rating per player. Rate again later to change it."),
    MENU_VISITOR_RATE_3_ACTION("menu.visitor.rate-3.action", "<cta>Click<subtext> to give three stars"),
    MENU_VISITOR_RATE_4_TITLE("menu.visitor.rate-4.title", "★★★★"),
    MENU_VISITOR_RATE_4_CRUMB("menu.visitor.rate-4.crumb", "Four stars"),
    MENU_VISITOR_RATE_4_DESCRIPTION(
            "menu.visitor.rate-4.description", "One rating per player. Rate again later to change it."),
    MENU_VISITOR_RATE_4_ACTION("menu.visitor.rate-4.action", "<cta>Click<subtext> to give four stars"),
    MENU_VISITOR_RATE_5_TITLE("menu.visitor.rate-5.title", "★★★★★"),
    MENU_VISITOR_RATE_5_CRUMB("menu.visitor.rate-5.crumb", "Five stars"),
    MENU_VISITOR_RATE_5_DESCRIPTION(
            "menu.visitor.rate-5.description", "One rating per player. Rate again later to change it."),
    MENU_VISITOR_RATE_5_ACTION("menu.visitor.rate-5.action", "<cta>Click<subtext> to give five stars"),
    MENU_VISITOR_TITLE("menu.visitor.title", "Visit"),
    MENU_VISITOR_TIP_TITLE("menu.visitor.tip.title", "Tip"),
    MENU_VISITOR_TIP_CRUMB("menu.visitor.tip.crumb", "Thank the builder"),
    MENU_VISITOR_TIP_DESCRIPTION("menu.visitor.tip.description", "Send the builder money, as much as you type."),
    MENU_VISITOR_TIP_OWNER_LABEL("menu.visitor.tip.owner.label", "Builder"),
    MENU_VISITOR_TIP_OWNER_VALUE("menu.visitor.tip.owner.value", "<value><plot_owner>"),
    MENU_VISITOR_TIP_ACTION("menu.visitor.tip.action", "<cta>Click<subtext> and type an amount"),
    MENU_VISITOR_TIP_PROMPT("menu.visitor.tip-prompt", "How much?"),
    MENU_VISITOR_SIGN_TITLE("menu.visitor.sign.title", "Sign the guestbook"),
    MENU_VISITOR_SIGN_CRUMB("menu.visitor.sign.crumb", "Leave a line"),
    MENU_VISITOR_SIGN_DESCRIPTION(
            "menu.visitor.sign.description", "Write a line in this plot's guestbook. A right click reads it."),
    MENU_VISITOR_SIGN_ACTION(
            "menu.visitor.sign.action", "<cta>Click<subtext> to write<br><cta>Right click<subtext> to read"),
    MENU_VISITOR_SIGN_PROMPT("menu.visitor.sign-prompt", "What do you want to say?"),
    MENU_VISITOR_FOLLOW_TITLE("menu.visitor.follow.title", "Follow"),
    MENU_VISITOR_FOLLOW_CRUMB("menu.visitor.follow.crumb", "Hear what they build"),
    MENU_VISITOR_FOLLOW_DESCRIPTION(
            "menu.visitor.follow.description", "Hear when this builder builds something new. A right click stops it."),
    MENU_VISITOR_FOLLOW_OWNER_LABEL("menu.visitor.follow.owner.label", "Builder"),
    MENU_VISITOR_FOLLOW_OWNER_VALUE("menu.visitor.follow.owner.value", "<value><plot_owner>"),
    MENU_VISITOR_FOLLOW_ACTION(
            "menu.visitor.follow.action", "<cta>Click<subtext> to follow<br><cta>Right click<subtext> to stop"),
    MENU_VISITOR_SESSION_TITLE("menu.visitor.session.title", "Join the session"),
    MENU_VISITOR_SESSION_CRUMB("menu.visitor.session.crumb", "Build here too"),
    MENU_VISITOR_SESSION_DESCRIPTION(
            "menu.visitor.session.description",
            "Build here while the owner has a session open. A right click leaves it."),
    MENU_VISITOR_SESSION_ACTION(
            "menu.visitor.session.action", "<cta>Click<subtext> to join<br><cta>Right click<subtext> to leave"),
    MENU_VISITOR_BUY_TITLE("menu.visitor.buy.title", "Buy"),
    MENU_VISITOR_BUY_CRUMB("menu.visitor.buy.crumb", "When it is for sale"),
    MENU_VISITOR_BUY_DESCRIPTION("menu.visitor.buy.description", "Buy this plot, if its owner has put it up for sale."),
    MENU_VISITOR_BUY_ACTION("menu.visitor.buy.action", "<cta>Click<subtext> to buy it"),
    MENU_VISITOR_BUY_CONFIRM("menu.visitor.buy-confirm", "Buy this plot?"),
    MENU_VISITOR_RENT_TITLE("menu.visitor.rent.title", "Rent"),
    MENU_VISITOR_RENT_CRUMB("menu.visitor.rent.crumb", "When it is offered"),
    MENU_VISITOR_RENT_DESCRIPTION(
            "menu.visitor.rent.description", "Rent this plot, if its owner has put it up to rent."),
    MENU_VISITOR_RENT_ACTION("menu.visitor.rent.action", "<cta>Click<subtext> to rent it"),
    MENU_VISITOR_RENT_CONFIRM("menu.visitor.rent-confirm", "Rent this plot?"),
    MENU_VISITOR_REPORT_TITLE("menu.visitor.report.title", "Report"),
    MENU_VISITOR_REPORT_CRUMB("menu.visitor.report.crumb", "Something is wrong"),
    MENU_VISITOR_REPORT_DESCRIPTION("menu.visitor.report.description", "Tell the staff what is wrong with this build."),
    MENU_VISITOR_REPORT_ACTION("menu.visitor.report.action", "<cta>Click<subtext> and say what"),
    MENU_VISITOR_REPORT_PROMPT("menu.visitor.report-prompt", "What is wrong?"),
    MENU_CHOICES_TITLE_FLOOR("menu.choices.title.floor", "Floors"),
    MENU_CHOICES_TITLE_WALL("menu.choices.title.wall", "Walls"),
    MENU_CHOICES_TITLE_BORDER("menu.choices.title.border", "Borders"),
    MENU_CHOICES_TITLE_GROUND("menu.choices.title.ground", "Grounds"),
    MENU_CHOICES_TITLE_BIOME("menu.choices.title.biome", "Biomes"),
    MENU_CHOICES_TITLE_TEMPLATE("menu.choices.title.template", "Layouts"),
    MENU_CHOICES_ROW_OPEN_TITLE("menu.choices.row.open.title", "<value><choice_name>"),
    MENU_CHOICES_ROW_OPEN_CRUMB("menu.choices.row.open.crumb", "Yours to use"),
    MENU_CHOICES_ROW_OPEN_ACTION("menu.choices.row.open.action", "<cta>Click<subtext> to use it"),
    MENU_CHOICES_ROW_LOCKED_TITLE("menu.choices.row.locked.title", "<value><choice_name>"),
    MENU_CHOICES_ROW_LOCKED_CRUMB("menu.choices.row.locked.crumb", "Locked"),
    MENU_CHOICES_ROW_LOCKED_DESCRIPTION(
            "menu.choices.row.locked.description", "Unlock it in the shop, or by levelling a plot up."),
    MENU_CHOICES_ROW_LOCKED_ACTION("menu.choices.row.locked.action", "<cta>Click<subtext> to see why"),
    MENU_CHOICES_EMPTY_TITLE("menu.choices.empty.title", "Nothing here"),
    MENU_CHOICES_EMPTY_CRUMB("menu.choices.empty.crumb", "None on offer"),
    MENU_CHOICES_EMPTY_DESCRIPTION("menu.choices.empty.description", "The server has not set any up yet."),
    MENU_MINE_TITLE("menu.mine.title", "My plots"),
    MENU_MINE_ROW_TITLE("menu.mine.row.title", "<value><plot_title>"),
    MENU_MINE_ROW_CRUMB("menu.mine.row.crumb", "Yours"),
    MENU_MINE_ROW_ID_LABEL("menu.mine.row.id.label", "Where"),
    MENU_MINE_ROW_ID_VALUE("menu.mine.row.id.value", "<value><plot_id>"),
    MENU_MINE_ROW_RATING_LABEL("menu.mine.row.rating.label", "Rating"),
    MENU_MINE_ROW_RATING_VALUE("menu.mine.row.rating.value", "<value><plot_rating>"),
    MENU_MINE_ROW_LEVEL_LABEL("menu.mine.row.level.label", "Level"),
    MENU_MINE_ROW_LEVEL_VALUE("menu.mine.row.level.value", "<value><plot_level>"),
    MENU_MINE_ROW_ACTION(
            "menu.mine.row.action", "<cta>Click<subtext> to go there<br><cta>Right click<subtext> for its panel"),
    MENU_MINE_EMPTY_TITLE("menu.mine.empty.title", "No plots yet"),
    MENU_MINE_EMPTY_CRUMB("menu.mine.empty.crumb", "Get your first"),
    MENU_MINE_EMPTY_DESCRIPTION("menu.mine.empty.description", "Claim a free plot with the green wool below."),
    MENU_LEVEL_GIVES_PLOTS("menu.level.gives.plots", "plots +<count>"),
    MENU_LEVEL_GIVES_MERGES("menu.level.gives.merges", "merges +<count>"),
    MENU_LEVEL_GIVES_ENTRIES("menu.level.gives.entries", "shop entries +<count>"),
    MENU_LEVEL_GIVES_FLAG("menu.level.gives.flag", "flag: <flag>"),
    CONTEST_EDITOR_CRUMB("contest.editor.crumb", "Contest setting"),
    WORLD_EDITOR_CRUMB("world.editor.crumb", "World setting"),
    MENU_EDITOR_NOW("menu.editor.now", "Now"),
    MENU_EDITOR_UNSET("menu.editor.unset", "not set"),
    MENU_EDITOR_TYPE("menu.editor.type", "<cta>Click<subtext> to type a new one"),
    MENU_EDITOR_STEP(
            "menu.editor.step",
            "<cta>Click<subtext> to raise it<br><cta>Right click<subtext> to lower it<br><cta>Shift<subtext> for bigger steps"),
    MENU_EDITOR_NEXT("menu.editor.next", "<cta>Click<subtext> for the next one"),
    CONTEST_EDITOR_ABOUT_NAME(
            "contest.editor.about.name", "The name players read on the contest's tiles, boards and announcements."),
    CONTEST_EDITOR_ABOUT_THEME("contest.editor.about.theme", "What entrants are asked to build."),
    CONTEST_EDITOR_ABOUT_DESCRIPTION(
            "contest.editor.about.description",
            "Longer words under the theme, shown where the contest is read in full."),
    CONTEST_EDITOR_ABOUT_HIDE_THEME(
            "contest.editor.about.hide-theme", "Keep the theme hidden until building opens, so nobody starts early."),
    CONTEST_EDITOR_ABOUT_HIDE_BUILDER(
            "contest.editor.about.hide-builder", "Judges and voters see an entry without the name of who built it."),
    CONTEST_EDITOR_ABOUT_ENTRY_MODE(
            "contest.editor.about.entry-mode",
            "Whether entrants build on a plot of their own or are handed a fresh one."),
    CONTEST_EDITOR_ABOUT_CAPACITY("contest.editor.about.capacity", "How many may enter. Zero is no limit."),
    CONTEST_EDITOR_ABOUT_BUILDING("contest.editor.about.building", "How long entrants have to build."),
    CONTEST_EDITOR_ABOUT_LOCKED(
            "contest.editor.about.locked",
            "How long entries stand untouched after building ends and before judging opens."),
    CONTEST_EDITOR_ABOUT_JUDGING("contest.editor.about.judging", "How long the vote stays open."),
    CONTEST_EDITOR_ABOUT_REPEAT(
            "contest.editor.about.repeat", "Whether the contest runs once or comes round again by itself."),
    CONTEST_EDITOR_ABOUT_FEE("contest.editor.about.fee", "What a player pays to enter. Zero is free."),
    CONTEST_EDITOR_ABOUT_PUBLIC_SHARE(
            "contest.editor.about.public-share",
            "How much of the score comes from players' votes; the jury decides the rest."),
    CONTEST_EDITOR_ABOUT_STOOD_FOR(
            "contest.editor.about.stood-for", "How long a voter must stand in an entry before their vote counts."),
    CONTEST_EDITOR_ABOUT_JURY_PERMISSION(
            "contest.editor.about.jury-permission",
            "The permission a player needs to judge. With none set there is no jury."),
    CONTEST_EDITOR_ABOUT_AFTERWARDS(
            "contest.editor.about.afterwards", "What happens to the plots the contest handed out once it is over."),
    WORLD_EDITOR_ABOUT_MAX_PLOTS("world.editor.about.max-plots", "How many plots one player may hold in this world."),
    WORLD_EDITOR_ABOUT_STARTER(
            "world.editor.about.starter", "A kept layout every new plot here starts with. Empty is bare ground."),
    WORLD_EDITOR_ABOUT_PRICE_FIRST(
            "world.editor.about.price-first", "What a player pays for their first plot here. Zero is free."),
    WORLD_EDITOR_ABOUT_PRICE_STEP(
            "world.editor.about.price-step", "What each plot after the first adds to the price, by the curve below."),
    WORLD_EDITOR_ABOUT_PRICE_CURVE(
            "world.editor.about.price-curve", "How the price climbs with every plot a player already holds."),
    WORLD_EDITOR_ABOUT_PRICE_CURRENCY("world.editor.about.price-currency", "Which money plots here are priced in."),
    WORLD_EDITOR_ABOUT_REFUND(
            "world.editor.about.refund", "How much of the price comes back when a player hands a plot in."),
    WORLD_EDITOR_ABOUT_ENTITY_DEFAULT(
            "world.editor.about.entity-default", "How many of one kind of mob or entity may stand on a plot."),
    WORLD_EDITOR_ABOUT_ENTITY_TOTAL("world.editor.about.entity-total", "How many entities in all may stand on a plot."),
    WORLD_EDITOR_ABOUT_GAME_MODE(
            "world.editor.about.game-mode", "The game mode a player is put into on entering this world."),
    WORLD_EDITOR_ABOUT_VISIT_POLICY("world.editor.about.visit-policy", "Who may come onto a plot just claimed here."),
    WORLD_EDITOR_ABOUT_GUARD_EDITS(
            "world.editor.about.guard-edits",
            "Keep a world editing tool's changes inside the plot of whoever uses it."),
    WORLD_EDITOR_ABOUT_WALLS_EDITABLE(
            "world.editor.about.walls-editable", "Let owners break and place blocks on the wall round their plot."),
    CONTEST_EDITOR_REPEATS_ONCE("contest.editor.repeats.once", "once"),
    CONTEST_EDITOR_REPEATS_WEEKLY("contest.editor.repeats.weekly", "every week"),
    CONTEST_EDITOR_REPEATS_MONTHLY("contest.editor.repeats.monthly", "every four weeks"),
    CONTEST_EDITOR_AFTERWARDS_POOL("contest.editor.afterwards-words.return-to-the-pool", "back to the pool"),
    CONTEST_EDITOR_AFTERWARDS_KEPT("contest.editor.afterwards-words.leave-with-the-entrant", "kept by the entrant"),
    WORLD_EDITOR_GAME_MODES_NONE("world.editor.game-modes.none", "keeps theirs"),
    WORLD_EDITOR_GAME_MODES_SURVIVAL("world.editor.game-modes.survival", "survival"),
    WORLD_EDITOR_GAME_MODES_CREATIVE("world.editor.game-modes.creative", "creative"),
    WORLD_EDITOR_GAME_MODES_ADVENTURE("world.editor.game-modes.adventure", "adventure"),
    WORLD_EDITOR_GAME_MODES_SPECTATOR("world.editor.game-modes.spectator", "spectator"),
    WORLD_EDITOR_CURVES_FLAT("world.editor.curves.flat", "every plot the same"),
    WORLD_EDITOR_CURVES_LINEAR("world.editor.curves.linear", "up by the step each time"),
    WORLD_EDITOR_CURVES_GEOMETRIC("world.editor.curves.geometric", "times the step each time"),
    MENU_MARKET_TITLE("menu.market.title", "Market"),
    MENU_MARKET_CONFIRM_SALE("menu.market.confirm.sale", "Buy this plot?"),
    MENU_MARKET_CONFIRM_RENT("menu.market.confirm.rent", "Rent this plot?"),
    MENU_MARKET_ROW_SALE_TITLE("menu.market.row.sale.title", "<value><market_plot>"),
    MENU_MARKET_ROW_SALE_CRUMB("menu.market.row.sale.crumb", "For sale"),
    MENU_MARKET_ROW_SALE_OWNER_LABEL("menu.market.row.sale.owner.label", "Seller"),
    MENU_MARKET_ROW_SALE_OWNER_VALUE("menu.market.row.sale.owner.value", "<value><market_owner>"),
    MENU_MARKET_ROW_SALE_PRICE_LABEL("menu.market.row.sale.price.label", "Price"),
    MENU_MARKET_ROW_SALE_PRICE_VALUE("menu.market.row.sale.price.value", "<value><market_price>"),
    MENU_MARKET_ROW_SALE_PERIOD_LABEL("menu.market.row.sale.period.label", "For"),
    MENU_MARKET_ROW_SALE_PERIOD_VALUE("menu.market.row.sale.period.value", "<value><market_period>"),
    MENU_MARKET_ROW_SALE_ACTION(
            "menu.market.row.sale.action", "<cta>Click<subtext> to go there<br><cta>Right click<subtext> to buy it"),
    MENU_MARKET_ROW_RENT_TITLE("menu.market.row.rent.title", "<value><market_plot>"),
    MENU_MARKET_ROW_RENT_CRUMB("menu.market.row.rent.crumb", "To rent"),
    MENU_MARKET_ROW_RENT_OWNER_LABEL("menu.market.row.rent.owner.label", "Owner"),
    MENU_MARKET_ROW_RENT_OWNER_VALUE("menu.market.row.rent.owner.value", "<value><market_owner>"),
    MENU_MARKET_ROW_RENT_PRICE_LABEL("menu.market.row.rent.price.label", "Rent"),
    MENU_MARKET_ROW_RENT_PRICE_VALUE("menu.market.row.rent.price.value", "<value><market_price>"),
    MENU_MARKET_ROW_RENT_PERIOD_LABEL("menu.market.row.rent.period.label", "For"),
    MENU_MARKET_ROW_RENT_PERIOD_VALUE("menu.market.row.rent.period.value", "<value><market_period>"),
    MENU_MARKET_ROW_RENT_ACTION(
            "menu.market.row.rent.action", "<cta>Click<subtext> to go there<br><cta>Right click<subtext> to rent it"),
    MENU_MARKET_EMPTY_TITLE("menu.market.empty.title", "Nothing on the market"),
    MENU_MARKET_EMPTY_CRUMB("menu.market.empty.crumb", "No plots for sale or rent"),
    MENU_MARKET_EMPTY_DESCRIPTION(
            "menu.market.empty.description",
            "An owner puts a plot up with /plot sell or /plot rent, and it shows here."),
    MENU_TIPS_TITLE("menu.tips.title", "Tips"),
    MENU_TIPS_ROW_TITLE("menu.tips.row.title", "<value><tip_amount>"),
    MENU_TIPS_ROW_CRUMB("menu.tips.row.crumb", "Tipped in all"),
    MENU_TIPS_ROW_DESCRIPTION("menu.tips.row.description", "What visitors have tipped this plot in this currency."),
    MENU_TIPS_EMPTY_TITLE("menu.tips.empty.title", "No tips yet"),
    MENU_TIPS_EMPTY_CRUMB("menu.tips.empty.crumb", "Nobody has tipped here"),
    MENU_TIPS_EMPTY_DESCRIPTION(
            "menu.tips.empty.description", "A visitor who likes the build can tip it with the gold nugget below."),

    MENU_TITLE_GALLERY("menu.gallery.title", "Builds"),
    MENU_GALLERY_ROW_TITLE("menu.gallery.row.title", "<value><plot_title>"),
    MENU_GALLERY_ROW_CRUMB("menu.gallery.row.crumb", "<plot_id>"),
    MENU_GALLERY_ROW_OWNER_LABEL("menu.gallery.row.owner.label", "Built by"),
    MENU_GALLERY_ROW_OWNER_VALUE("menu.gallery.row.owner.value", "<value><plot_owner>"),
    MENU_GALLERY_ROW_RATING_LABEL("menu.gallery.row.rating.label", "Rated"),
    MENU_GALLERY_ROW_RATING_VALUE("menu.gallery.row.rating.value", "<value><plot_rating>"),
    MENU_GALLERY_ROW_VOTES_LABEL("menu.gallery.row.votes.label", "Votes"),
    MENU_GALLERY_ROW_VOTES_VALUE("menu.gallery.row.votes.value", "<value><plot_votes>"),
    MENU_GALLERY_ROW_VISITS_LABEL("menu.gallery.row.visits.label", "Visitors"),
    MENU_GALLERY_ROW_VISITS_VALUE("menu.gallery.row.visits.value", "<value><plot_visits>"),
    MENU_GALLERY_ROW_TAGS_LABEL("menu.gallery.row.tags.label", "Tags"),
    MENU_GALLERY_ROW_TAGS_VALUE("menu.gallery.row.tags.value", "<value><plot_tags>"),
    MENU_GALLERY_ROW_ACTION(
            "menu.gallery.row.action", "<cta>Click<subtext> to go<br><cta>Right click<subtext> to read it"),
    MENU_GALLERY_EMPTY_TITLE("menu.gallery.empty.title", "Nothing here"),
    MENU_GALLERY_EMPTY_CRUMB("menu.gallery.empty.crumb", "Not with those filters"),
    MENU_GALLERY_EMPTY_DESCRIPTION(
            "menu.gallery.empty.description", "Clear a filter, or be the first to build something like it."),
    MENU_GALLERY_SORT_TITLE("menu.gallery.sort.title", "Order"),
    MENU_GALLERY_SORT_CRUMB("menu.gallery.sort.crumb", "What comes first"),
    MENU_GALLERY_SORT_NOW_LABEL("menu.gallery.sort.now.label", "Reading by"),
    MENU_GALLERY_SORT_NOW_VALUE("menu.gallery.sort.now.value", "<value><gallery_sort_word>"),
    MENU_GALLERY_SORT_FOUND_LABEL("menu.gallery.sort.found.label", "Found"),
    MENU_GALLERY_SORT_FOUND_VALUE("menu.gallery.sort.found.value", "<value><gallery_found>"),
    MENU_GALLERY_SORT_ACTION(
            "menu.gallery.sort.action",
            "<cta>Click<subtext> for the next order<br><cta>Right click<subtext> for the last"),
    MENU_GALLERY_SEARCH_TITLE("menu.gallery.search.title", "Search"),
    MENU_GALLERY_SEARCH_CRUMB("menu.gallery.search.crumb", "A name, or a builder"),
    MENU_GALLERY_SEARCH_DESCRIPTION(
            "menu.gallery.search.description", "Type a part of what a build is called, or of who made it."),
    MENU_GALLERY_SEARCH_ACTION(
            "menu.gallery.search.action", "<cta>Click<subtext> to type<br><cta>Right click<subtext> to clear it"),
    MENU_GALLERY_UNRATED_TITLE("menu.gallery.unrated.title", "Waiting for an opinion"),
    MENU_GALLERY_UNRATED_CRUMB("menu.gallery.unrated.crumb", "Nobody has said anything yet"),
    MENU_GALLERY_UNRATED_DESCRIPTION(
            "menu.gallery.unrated.description", "Show only the builds nobody has rated, and go and rate one."),
    MENU_GALLERY_UNRATED_ACTION(
            "menu.gallery.unrated.action", "<cta>Click<subtext> to show them<br><cta>Right click<subtext> to show all"),
    MENU_GALLERY_TAG_TITLE("menu.gallery.tag.title", "One kind of build"),
    MENU_GALLERY_TAG_CRUMB("menu.gallery.tag.crumb", "An example you can copy"),
    MENU_GALLERY_TAG_DESCRIPTION(
            "menu.gallery.tag.description", "Show only the builds wearing this tag. Copy the button for your own."),
    MENU_GALLERY_TAG_ACTION(
            "menu.gallery.tag.action", "<cta>Click<subtext> to filter<br><cta>Right click<subtext> to clear it"),
    MENU_TITLE_GUESTBOOK("menu.guestbook.title", "Guestbook"),
    MENU_CONTEST_TITLE("menu.contest.title", "<h:'Contests'>"),
    MENU_CONTEST_ROW_TITLE("menu.contest.row.title", "<value><contest_name>"),
    MENU_CONTEST_ROW_PHASE_LABEL("menu.contest.row.phase.label", "Now"),
    MENU_CONTEST_ROW_PHASE_VALUE("menu.contest.row.phase.value", "<value><contest_standing>"),
    CONTEST_MODE_OWN_PLOT("contest-mode.own-plot", "their own plot"),
    CONTEST_MODE_FRESH_PLOT("contest-mode.fresh-plot", "a fresh plot"),
    CONTEST_PHASE_ANNOUNCED("contest-phase.announced", "announced"),
    CONTEST_PHASE_BUILDING("contest-phase.building", "building"),
    CONTEST_PHASE_LOCKED("contest-phase.locked", "locked"),
    CONTEST_PHASE_JUDGING("contest-phase.judging", "judging"),
    CONTEST_PHASE_CLOSED("contest-phase.closed", "closed"),
    CATEGORY_OVERALL("category.overall", "Overall"),
    FEEL_KIND_MUSIC("feel-kind.music", "music"),
    FEEL_KIND_AMBIENCE("feel-kind.ambience", "ambience"),
    FEEL_KIND_TIME("feel-kind.time", "time"),
    FEEL_KIND_WEATHER("feel-kind.weather", "weather"),
    FEEL_KIND_HOLOGRAM("feel-kind.hologram", "sign"),
    SORT_WORD_TRENDING("sort-word.trending", "trending"),
    SORT_WORD_RATING("sort-word.rating", "rating"),
    SORT_WORD_VISITS("sort-word.visits", "visits"),
    SORT_WORD_NEWEST("sort-word.newest", "newest"),
    SORT_WORD_OLDEST("sort-word.oldest", "oldest"),
    SORT_WORD_TIPS("sort-word.tips", "tips"),
    SORT_WORD_PLACE("sort-word.place", "place"),
    SORT_WORD_SCORE("sort-word.score", "score"),
    MENU_CONTEST_ROW_THEME_LABEL("menu.contest.row.theme.label", "Theme"),
    MENU_CONTEST_ROW_THEME_VALUE("menu.contest.row.theme.value", "<value><contest_theme>"),
    MENU_CONTEST_ENTER_TITLE("menu.contest.enter.title", "Enter one"),
    MENU_CONTEST_ENTER_CRUMB("menu.contest.enter.crumb", "Stand on the build you want to enter"),
    MENU_CONTEST_NONE_TITLE("menu.contest.none.title", "No contests yet"),
    MENU_CONTEST_NONE_CRUMB("menu.contest.none.crumb", "The operator has not written one"),
    MENU_CONTEST_HALL_TITLE("menu.contest.hall.title", "The hall of fame"),
    MENU_CONTEST_HALL_CRUMB("menu.contest.hall.crumb", "Every contest this server has closed"),
    MENU_SCORECARD_TITLE("menu.scorecard.title", "<h:'Score this build'>"),
    MENU_SCORECARD_ROW_TITLE("menu.scorecard.row.title", "<value><card_category>"),
    MENU_SCORECARD_ROW_CRUMB("menu.scorecard.row.crumb", "<card_stars> of 5"),
    MENU_SCORECARD_ROW_ACTION(
            "menu.scorecard.row.action", "<cta>Click<subtext> to raise it<br><cta>Right click<subtext> to lower it"),
    MENU_SCORECARD_SEND_TITLE("menu.scorecard.send.title", "Send the card"),
    MENU_SCORECARD_SEND_CRUMB("menu.scorecard.send.crumb", "<card_contest>"),
    MENU_SCORECARD_BY_CATEGORY_TITLE("menu.scorecard.by-category.title", "Scored by part"),
    MENU_SCORECARD_BY_CATEGORY_CRUMB("menu.scorecard.by-category.crumb", "Every line counts"),
    MENU_SCORECARD_BY_CATEGORY_DESCRIPTION(
            "menu.scorecard.by-category.description",
            "Score each line above, then send the card. The lines go together, as one vote."),
    MENU_SCORECARD_NEXT_TITLE("menu.scorecard.next.title", "The next build"),
    MENU_SCORECARD_NEXT_CRUMB("menu.scorecard.next.crumb", "Leave this one as it stands"),
    MENU_GUESTBOOK_NOTE_TITLE("menu.guestbook.note.title", "<value><note_author>"),
    MENU_GUESTBOOK_NOTE_CRUMB("menu.guestbook.note.crumb", "<note_when>"),
    MENU_GUESTBOOK_NOTE_TEXT_LABEL("menu.guestbook.note.text.label", "Wrote"),
    MENU_GUESTBOOK_NOTE_TEXT_VALUE("menu.guestbook.note.text.value", "<value><note_text>"),
    MENU_GUESTBOOK_NOTE_ACTION(
            "menu.guestbook.note.action", "<cta>Click<subtext> to pin it<br><cta>Right click<subtext> to take it out"),
    MENU_GUESTBOOK_EMPTY_TITLE("menu.guestbook.empty.title", "Nothing written yet"),
    MENU_GUESTBOOK_EMPTY_CRUMB("menu.guestbook.empty.crumb", "Be the first"),
    MENU_GUESTBOOK_EMPTY_DESCRIPTION(
            "menu.guestbook.empty.description", "Leave a line about what you think of this build."),
    MENU_GUESTBOOK_SIGN_TITLE("menu.guestbook.sign.title", "Leave a note"),
    MENU_GUESTBOOK_SIGN_CRUMB("menu.guestbook.sign.crumb", "The builder will read it"),
    MENU_GUESTBOOK_SIGN_DESCRIPTION(
            "menu.guestbook.sign.description", "Say what you think of this build. Everybody who visits reads it."),
    MENU_GUESTBOOK_SIGN_ACTION("menu.guestbook.sign.action", "<cta>Click<subtext> to write"),
    MENU_BUTTON_PREVIOUS("menu.button.previous", "<accent>← Previous page"),
    MENU_BUTTON_NEXT("menu.button.next", "<accent>→ Next page"),
    MENU_BUTTON_BACK("menu.button.back", "<accent>« Back"),

    PLOT_RATED("plot.rate.rated", "<tag:'PLOTS'> <body>You gave this plot <value><stars><body> out of five."),
    PLOT_RATE_CHANGED(
            "plot.rate.changed", "<tag:'PLOTS'> <body>You changed your rating to <value><stars><body> out of five."),
    PLOT_RATE_YOUR_OWN("plot.rate.your-own", "<etag:'ERROR'> <body>You cannot rate your own plot."),
    PLOT_RATE_YOU_BUILD_HERE(
            "plot.rate.you-build-here", "<etag:'ERROR'> <body>You build here, so you are not an audience."),
    PLOT_RATE_STAY_LONGER(
            "plot.rate.stay-longer",
            "<etag:'ERROR'> <body>Look around first. Stay <value><needed><body> seconds, and you have stayed <value><stood><body>."),
    PLOT_RATE_WAIT(
            "plot.rate.wait",
            "<etag:'ERROR'> <body>You rated this lately. You may change it in <value><left><body> minutes."),
    PLOT_RATE_NO_SUCH_PART(
            "plot.rate.no-such-part",
            "<etag:'ERROR'> <body>There is no <value><named><body> to rate here. This server asks for"
                    + " <value><asked><body>."),
    PLOT_INFO_RATING_PART("plot.info.rating-part", "<muted><part><body>  <value><average><body> out of five"),
    PLOT_RATE_OUT_OF_RANGE("plot.rate.out-of-range", "<etag:'ERROR'> <body>A rating is one to five."),
    PLOT_INFO_RATING("plot.info.rating", "<muted>rating<body>  <value><average><body> out of five <muted>(<votes>)"),
    PLOT_INFO_UNRATED("plot.info.unrated", "<muted>rating<body>  <dim>nobody has said"),

    PLOT_VISIT_REFUSED("plot.visit.refused", "<etag:'ERROR'> <body>This plot is not open to visitors."),
    PLOT_VISIT_GATE_SHUT(
            "plot.visit.gate-shut",
            "<etag:'ERROR'> <body>The owner is not letting anybody in right now. Try again later."),
    PLOT_VISIT_TRUSTED_ONLY(
            "plot.visit.trusted-only", "<etag:'ERROR'> <body>Only the people who build here may come in."),
    PLOT_POLICY_SET("plot.policy.set", "<tag:'PLOTS'> <body>This plot is now <value><policy><body>."),
    PLOT_POLICY_UNKNOWN(
            "plot.policy.unknown",
            "<etag:'ERROR'> <body><value><input><body> is not one of <value>open<body>, <value>trusted<body>"
                    + " or <value>closed<body>."),
    PLOT_POLICY_OPEN("plot.policy.open", "open to everybody"),
    PLOT_POLICY_TRUSTED("plot.policy.trusted", "open to the people who build here"),
    PLOT_POLICY_CLOSED("plot.policy.closed", "closed"),
    PLOT_LISTED("plot.listing.listed", "<tag:'PLOTS'> <body>The gallery shows this plot again."),
    PLOT_HIDDEN("plot.listing.hidden", "<tag:'PLOTS'> <body>The gallery will leave this plot out."),

    PLOT_TAG_ADDED("plot.tag.added", "<tag:'PLOTS'> <body>This plot now wears <value><tag><body>."),
    PLOT_TAG_REMOVED("plot.tag.removed", "<tag:'PLOTS'> <body>This plot no longer wears <value><tag><body>."),
    PLOT_TAG_UNKNOWN("plot.tag.unknown", "<etag:'ERROR'> <body>There is no tag called <value><input><body>."),
    PLOT_TAG_NOT_PERMITTED("plot.tag.not-permitted", "<etag:'ERROR'> <body><value><tag><body> is not yours to use."),
    PLOT_TAG_FULL(
            "plot.tag.full",
            "<etag:'ERROR'> <body>A plot wears <value><limit><body> tags at most. Take one off first."),
    PLOT_TAG_HEADER("plot.tag.header", "<h:'What this plot wears'>"),
    PLOT_TAG_LINE("plot.tag.line", "<value><tag>"),
    PLOT_TAG_NONE("plot.tag.none", "<dim>nothing yet"),
    PLOT_TAG_AVAILABLE_HEADER("plot.tag.available-header", "<h:'What it could wear'>"),

    PLOT_RANDOM_GOING("plot.random.going", "<tag:'PLOTS'> <body>Have a look at what <value><owner><body> built."),
    PLOT_RANDOM_NONE("plot.random.none", "<etag:'ERROR'> <body>There is nothing left you have not already seen."),

    PLOT_NOTE_WRITTEN("plot.note.written", "<tag:'PLOTS'> <body>You left a note on this plot."),
    PLOT_NOTE_REMOVED("plot.note.removed", "<tag:'PLOTS'> <body>That note is gone."),
    PLOT_NOTE_PINNED("plot.note.pinned", "<tag:'PLOTS'> <body>That note is at the top of the book now."),
    PLOT_NOTE_YOUR_OWN(
            "plot.note.your-own", "<etag:'ERROR'> <body>A guestbook is what visitors leave. You build here."),
    PLOT_NOTE_TOO_SOON(
            "plot.note.too-soon",
            "<etag:'ERROR'> <body>You wrote here lately. You may write again in <value><left><body> minutes."),
    PLOT_NOTE_TOO_LONG(
            "plot.note.too-long", "<etag:'ERROR'> <body>A note takes <value><limit><body> characters at most."),
    PLOT_NOTE_NOT_ALLOWED("plot.note.not-allowed", "<etag:'ERROR'> <body>That is not something you may write here."),
    PLOT_NOTE_NOT_YOURS("plot.note.not-yours", "<etag:'ERROR'> <body>That note is not yours to move."),
    PLOT_NOTE_NO_SUCH("plot.note.no-such", "<etag:'ERROR'> <body>There is no note there any more."),
    PLOT_NOTE_HOW("plot.note.how", "<tag:'PLOTS'> <body>Write <value><command> <body>and then what you want to say."),

    PLOT_TIP_PAID("plot.tip.paid", "<tag:'PLOTS'> <body>You tipped <value><owner><body> <value><amount><body>."),
    PLOT_TIP_RECEIVED(
            "plot.tip.received", "<tag:'PLOTS'> <body><value><player><body> tipped you <value><amount><body>."),
    PLOT_TIP_YOUR_OWN("plot.tip.your-own", "<etag:'ERROR'> <body>You build here, so this would be your own money."),
    PLOT_TIP_NO_SUCH_CURRENCY(
            "plot.tip.no-such-currency", "<etag:'ERROR'> <body>This server has no money called <value><input><body>."),
    PLOT_TIP_NOT_READY(
            "plot.tip.not-ready",
            "<etag:'ERROR'> <body><value><currency><body> cannot be used on this server yet. Tell an operator."),
    PLOT_TIP_NOT_WHOLE(
            "plot.tip.not-whole", "<etag:'ERROR'> <body><value><currency><body> comes in whole numbers only."),
    PLOT_TIP_OUT_OF_RANGE(
            "plot.tip.out-of-range",
            "<etag:'ERROR'> <body>A tip is between <value><least><body> and <value><most><body>."),
    PLOT_TIP_NOT_ENOUGH("plot.tip.not-enough", "<etag:'ERROR'> <body>You have <value><held><body>."),
    PLOT_TIP_OWNER_AWAY(
            "plot.tip.owner-away",
            "<etag:'ERROR'> <body>They are not online, and <value><currency><body> cannot reach them. Nothing was"
                    + " taken."),
    PLOT_TIP_PUT_BACK(
            "plot.tip.put-back",
            "<etag:'ERROR'> <body>The payment did not go through, so your <value><amount><body> is back."),
    PLOT_TIP_STUCK(
            "plot.tip.stuck",
            "<etag:'ERROR'> <body>The payment did not go through and your <value><amount><body> could not be put"
                    + " back. The console has a line for an operator to repay it."),
    PLOT_TIP_HEADER("plot.tip.header", "<h:'What this plot has been tipped'>"),
    PLOT_TIP_LINE("plot.tip.line", "<value><amount>"),
    PLOT_TIP_NONE("plot.tip.none", "<dim>nothing yet"),

    PLOT_PRICE_PAID("plot.price.paid", "<tag:'PLOTS'> <body>You paid <value><price><body> for this plot."),
    PLOT_PRICE_NOT_ENOUGH("plot.price.not-enough", "<etag:'ERROR'> <body>This plot costs <value><price><body>."),
    PLOT_PRICE_CANNOT_BE_PAID(
            "plot.price.cannot-be-paid",
            "<etag:'ERROR'> <body>This world prices plots in <value><currency><body>, which this server"
                    + " cannot take. Tell an operator."),
    PLOT_PRICE_PUT_BACK(
            "plot.price.put-back",
            "<etag:'ERROR'> <body>The plot could not be taken, so your <value><price><body> is back."),
    PLOT_PRICE_NEXT("plot.price.next", "<tag:'PLOTS'> <body>Your next plot here costs <value><price><body>."),
    PLOT_PRICE_FREE("plot.price.free", "<tag:'PLOTS'> <body>Plots are free in this world."),
    PLOT_REFUNDED("plot.price.refunded", "<tag:'PLOTS'> <body>You were given <value><price><body> back."),
    PLOT_REFUND_FAILED(
            "plot.price.refund-failed",
            "<etag:'ERROR'> <body>The money could not be moved. An operator has the details."),

    PLOT_SESSION_OPENED(
            "plot.session.opened",
            "<tag:'PLOTS'> <body>Your plot is open for <value><length><body> minutes. Others may"
                    + " <value><command><body>."),
    PLOT_SESSION_CLOSED("plot.session.closed", "<tag:'PLOTS'> <body>The session on your plot is over."),
    PLOT_SESSION_ENDED(
            "plot.session.ended",
            "<tag:'PLOTS'> <body>The session on <value><plot><body> has ended, so you cannot build there any"
                    + " more."),
    PLOT_SESSION_JOINED(
            "plot.session.joined", "<tag:'PLOTS'> <body>You may build here for <value><left><body> more minutes."),
    PLOT_SESSION_LEFT("plot.session.left", "<tag:'PLOTS'> <body>You have stopped building here."),
    PLOT_SESSION_NOT_OPEN("plot.session.not-open", "<etag:'ERROR'> <body>This plot is not open for building."),
    PLOT_SESSION_TOO_LONG(
            "plot.session.too-long",
            "<etag:'ERROR'> <body>A session runs for <value><longest><body> minutes at most. Trust them"
                    + " instead if you want longer."),
    PLOT_SESSION_FULL(
            "plot.session.full", "<etag:'ERROR'> <body>This session is full. It holds <value><most><body> at most."),
    PLOT_SESSION_ALREADY_BUILDS("plot.session.already-builds", "<etag:'ERROR'> <body>You can already build here."),
    REFUSED_BEING_JUDGED(
            "refused.being-judged",
            "<etag:'ERROR'> <body>This build is in a contest that is being judged, so nothing on it may"
                    + " change until that is over."),
    CONTEST_FEE_PAID("contest.fee.paid", "<tag:'PLOTS'> <body>Entry fee paid: <value><fee><body>."),
    CONTEST_FEE_NOT_ENOUGH(
            "contest.fee.not-enough", "<etag:'ERROR'> <body>Entering costs <value><fee><body> and you have less."),
    CONTEST_FEE_CANNOT_BE_PAID(
            "contest.fee.cannot-be-paid",
            "<etag:'ERROR'> <body>This server cannot take <value><currency><body> right now. Nothing was taken."),
    CONTEST_FEE_PUT_BACK(
            "contest.fee.put-back", "<tag:'PLOTS'> <body>You are not in, so your <value><fee><body> is back."),
    CONTEST_FEE_STUCK(
            "contest.fee.stuck",
            "<etag:'ERROR'> <body>You are not in and your <value><fee><body> did not come back. Tell your staff."),
    CONTEST_CARD_NEXT("contest.card.next", "<tag:'PLOTS'> <body>Type <value><command><body> for the next build."),
    CONTEST_CARD_HOW_TO_ENTER(
            "contest.card.how-to-enter",
            "<tag:'PLOTS'> <body>Stand on the build you want to enter and type <value><command><body>."),
    CONTEST_ENTERED("contest.entered", "<tag:'PLOTS'> <body>Your build is in <value><contest><body>."),
    CONTEST_JOINED("contest.joined", "<tag:'PLOTS'> <body>You have joined the team on this build."),
    CONTEST_WITHDRAWN("contest.withdrawn", "<tag:'PLOTS'> <body>You are out of <value><contest><body>."),
    CONTEST_NOT_ACCEPTING(
            "contest.not-accepting",
            "<etag:'ERROR'> <body>That contest is <value><phase><body>, so it is not taking entries."),
    CONTEST_TOO_LATE_TO_LEAVE(
            "contest.too-late-to-leave",
            "<etag:'ERROR'> <body>That contest is <value><phase><body>, so it is too late to leave it."),
    CONTEST_FULL(
            "contest.full", "<etag:'ERROR'> <body>That contest is full. It takes <value><capacity><body> at most."),
    CONTEST_ALREADY_IN("contest.already-in", "<etag:'ERROR'> <body>You are already in that contest."),
    CONTEST_NOT_IN("contest.not-in", "<etag:'ERROR'> <body>You are not in that contest."),
    CONTEST_INVITED(
            "contest.invited",
            "<tag:'PLOTS'> <body>You asked <value><who><body> onto your team in <value><contest><body>."),
    CONTEST_INVITATION(
            "contest.invitation",
            "<tag:'PLOTS'> <body><value><from><body> asks you onto their team in <value><contest><body>. Type"
                    + " <value><command><body> to join."),
    CONTEST_THEY_ARE_IN("contest.they-are-in", "<etag:'ERROR'> <body><value><who><body> is already in that contest."),
    CONTEST_NOT_INVITED(
            "contest.not-invited",
            "<etag:'ERROR'> <body>Nobody on that team has asked you, so it is not yours to join."),
    CONTEST_NOT_YOURS(
            "contest.not-yours", "<etag:'ERROR'> <body>You do not build here, so this is not yours to enter."),
    CONTEST_PLOT_ENTERED("contest.plot-entered", "<etag:'ERROR'> <body>This build is already entered."),
    CONTEST_WRONG_MODE(
            "contest.wrong-mode",
            "<etag:'ERROR'> <body>That contest hands out its own plots, so you do not bring one."),
    CONTEST_NO_INVITATIONS(
            "contest.no-invitations",
            "<etag:'ERROR'> <body>This contest is entered with a plot somebody holds, so nobody is invited. Trust"
                    + " them on the plot and they join from it."),
    CONTEST_ENTRIES_KEPT_BACK("contest.entries.kept-back", "a builder named when the result is out"),
    CONTEST_ENTRIES_HEADER("contest.entries.header", "<h:'What is entered'>"),
    CONTEST_ENTRIES_NONE("contest.entries.none", "<dim>nothing yet"),
    CONTEST_ENTRIES_LINE("contest.entries.line", "<value><who><dim> at <muted><plot>"),
    CONTEST_JUDGED("contest.judged", "<tag:'PLOTS'> <body>You gave this entry <value><stars><body> out of five."),
    CONTEST_JUDGE_CHANGED(
            "contest.judge-changed", "<tag:'PLOTS'> <body>You changed your score to <value><stars><body>."),
    CONTEST_NOT_JUDGING(
            "contest.not-judging",
            "<etag:'ERROR'> <body>That contest is <value><phase><body>, so there is nothing to judge."),
    CONTEST_NO_SUCH_ENTRY("contest.no-such-entry", "<etag:'ERROR'> <body>This build is not entered in that contest."),
    CONTEST_YOUR_OWN("contest.your-own", "<etag:'ERROR'> <body>You built this, so you do not judge it."),
    CONTEST_LOOK_LONGER(
            "contest.look-longer",
            "<etag:'ERROR'> <body>Look around first. Stay <value><needed><body> seconds, and you have stayed"
                    + " <value><stood><body>."),
    CONTEST_WRONG_CATEGORIES(
            "contest.wrong-categories",
            "<etag:'ERROR'> <body>A judge scores every category: <value><categories><body>."),
    CONTEST_NOT_A_JUDGE("contest.not-a-judge", "<etag:'ERROR'> <body>Only a judge scores by category."),
    CONTEST_JURY_ONLY("contest.jury-only", "<etag:'ERROR'> <body>A jury decides this one. Your vote would not count."),
    CONTEST_TOUR_NEXT("contest.tour.next", "<tag:'PLOTS'> <body>Taking you to an entry you have not judged."),
    CONTEST_TOUR_DONE("contest.tour.done", "<tag:'PLOTS'> <body>You have judged everything in that contest."),
    CONTEST_STANDING_HEADER("contest.standing.header", "<h:'How it stands'>"),
    CONTEST_STANDING_LINE(
            "contest.standing.line",
            "<value><place><dim>. <value><who><body> <value><score><dim>, votes: <value><votes>"),
    CONTEST_STANDING_EMPTY("contest.standing.empty", "<dim>nothing is entered"),
    CONTEST_STANDING_HIDDEN("contest.standing.hidden", "<dim>the scores are kept back until judging closes"),
    PLOT_EXPIRY_WARNING(
            "plot.expiry.warning",
            "<warn>You were away long enough to be warned: <value><days><warn> more days and <value><count><warn>"
                    + " of your plots would have been marked as abandoned. Coming back has started the count again."),
    PLOT_EXPIRY_MEMBER_WARNING(
            "plot.expiry.member-warning",
            "<warn>Plots you build on whose owners have been away: <value><count><warn>. The nearest is marked as abandoned unless its owner comes back. Days left: <value><days><warn>."),
    PLOT_EXPIRY_MEMBER_MARKED(
            "plot.expiry.member-marked",
            "<etag:'ERROR'> <body><value><count><body> of the plots you build on are marked as abandoned. Ask a"
                    + " member of staff before one is released."),
    PLOT_EXPIRY_MARKED(
            "plot.expiry.marked",
            "<etag:'ERROR'> <body><value><count><body> of your plots were marked as abandoned while you were away."
                    + " They are yours again now, and staff may have released one already."),
    PLOT_REPORT_FILED("plot.report.filed", "<tag:'PLOTS'> <body>Thank you. Staff will look at this build."),
    PLOT_REPORT_YOUR_OWN(
            "plot.report.your-own", "<etag:'ERROR'> <body>You build here, so this is not yours to report."),
    PLOT_REPORT_ALREADY_OPEN(
            "plot.report.already-open",
            "<etag:'ERROR'> <body>You have already reported this build. Staff have not looked at it yet."),
    PLOT_REPORT_TOO_SOON(
            "plot.report.too-soon",
            "<etag:'ERROR'> <body>You reported something lately. You may report again in"
                    + " <value><left><body> seconds."),
    PLOT_REPORT_TOO_LONG(
            "plot.report.too-long", "<etag:'ERROR'> <body>A reason takes <value><limit><body> characters at most."),
    PLOT_REPORT_NOT_ALLOWED("plot.report.not-allowed", "<etag:'ERROR'> <body>That is not something you may write."),
    ADMIN_REPORTS_HEADER("admin.reports.header", "<h:'What is waiting'>"),
    ADMIN_REPORTS_NONE("admin.reports.none", "<dim>nothing is waiting"),
    ADMIN_REPORTS_LINE("admin.reports.line", "<value><plot><dim> reported by <muted><who><dim>: <body><reason>"),
    ADMIN_REPORT_DECIDED("admin.report.decided", "<tag:'PLOTS'> <body>Marked as <value><decision><body>."),
    TIME_DAYS("time.days", "<n>d"),
    TIME_HOURS("time.hours", "<n>h"),
    TIME_MINUTES("time.minutes", "<n>m"),
    TIME_SECONDS("time.seconds", "<n>s"),
    ADMIN_REPORT_WORD_VALID("admin.report.word.valid", "valid"),
    ADMIN_REPORT_WORD_CLEANED("admin.report.word.cleaned", "cleaned"),
    ADMIN_REPORT_WORD_UNFOUNDED("admin.report.word.unfounded", "unfounded"),
    ADMIN_REPORT_CHOOSE_FIRST(
            "admin.report.choose-first", "<etag:'ERROR'> <body>Click a report in the list first, then decide it here."),
    MENU_STAFF_CHOSEN("menu.staff.chosen", "<plot>, reported by <who>"),
    MENU_STAFF_NONE_CHOSEN("menu.staff.none-chosen", "none yet, click one in the list"),
    ADMIN_REPORT_NO_SUCH("admin.report.no-such", "<etag:'ERROR'> <body>There is no open report on that plot."),
    ADMIN_REPORT_ALREADY_DECIDED(
            "admin.report.already-decided", "<etag:'ERROR'> <body>Somebody has already decided that one."),
    PLOT_BANNED_OUT("plot.banned-out", "<etag:'ERROR'> <body>The owner has banned you from that plot."),
    ADMIN_REPORT_YOUR_OWN(
            "admin.report.your-own", "<etag:'ERROR'> <body>You filed that report, so somebody else decides it."),
    ADMIN_REPORT_UNKNOWN_DECISION(
            "admin.report.unknown-decision",
            "<etag:'ERROR'> <body>A decision is <value>valid<body>, <value>cleaned<body> or"
                    + " <value>unfounded<body>."),
    ADMIN_INACTIVE_HEADER("admin.inactive.header", "<h:'Plots nobody has come back to'>"),
    ADMIN_INACTIVE_NONE("admin.inactive.none", "<dim>nothing is marked"),
    ADMIN_INACTIVE_LINE(
            "admin.inactive.line", "<value><plot><dim> owned by <muted><owner><dim>, days away: <value><days>"),
    ADMIN_INACTIVE_OFF(
            "admin.inactive.off",
            "<etag:'ERROR'> <body>Nothing expires on this server. Set expiry.expire-after-days to turn it on."),
    ADMIN_INACTIVE_RELEASE_ASK(
            "admin.inactive.release-ask",
            "<warn>Releasing <value><plot><warn> hands the square to whoever claims it next, with its"
                    + " ratings, its guestbook and its tips. A picture is kept. Right click again to"
                    + " release it."),
    ADMIN_INACTIVE_RELEASED(
            "admin.inactive.released", "<tag:'PLOTS'> <body>Released <value><plot><body>. A picture was kept."),
    ADMIN_INACTIVE_RELEASE_FAILED(
            "admin.inactive.release-failed",
            "<etag:'ERROR'> <body><value><plot><body> was not released. The console has the reason."),
    ADMIN_INACTIVE_CAME_BACK(
            "admin.inactive.came-back",
            "<tag:'PLOTS'> <body>The owner of <value><plot><body> has come back, so it was not released."),
    PLOT_CHAT_ON("plot.chat.on", "<tag:'PLOTS'> <body>You are talking to the plot you are standing in."),
    PLOT_CHAT_OFF("plot.chat.off", "<tag:'PLOTS'> <body>You are talking to the server again."),
    PLOT_CHAT_LINE("plot.chat.line", "<dim>[<accent>plot<dim>] <value><player><dim>: <body><message>"),
    PLOT_CHAT_WATCHED("plot.chat.watched", "<dim>[<muted><plot><dim>] <value><player><dim>: <body><message>"),
    PLOT_CHAT_CLOSED(
            "plot.chat.closed",
            "<etag:'ERROR'> <body>The owner has closed this plot's channel, so you are talking to the" + " server."),
    BOARD_NAME_RATING("board-name.rating", "Highest rated"),
    BOARD_NAME_TRENDING("board-name.trending", "Trending now"),
    BOARD_NAME_VISITS("board-name.visits", "Most visited"),
    BOARD_NAME_TIPS("board-name.tips", "Most tipped"),
    BOARD_NAME_LEVEL("board-name.level", "Highest level"),
    BOARD_NAME_HONOURS("board-name.honours", "Contest honours"),
    PLOT_BOARD_HEADER("plot.board.header", "<accent><board>"),
    PLOT_BOARD_LINE("plot.board.line", "<value><place><dim>. <value><name><body> <value><score>"),
    PLOT_BOARD_EMPTY("plot.board.empty", "<dim>nothing on this one yet"),
    PLOT_BOARD_PLANTED(
            "plot.board.planted",
            "<tag:'PLOTS'> <body>The board <value><name><body> stands here. Move it in boards.conf."),
    PLOT_BOARD_NOT_PLANTED(
            "plot.board.not-planted",
            "<etag:'ERROR'> <body><value><name><body> could not be written. The console holds the reason."),
    PLOT_BOARD_UPROOTED("plot.board.uprooted", "<tag:'PLOTS'> <body>The board <value><name><body> is taken down."),
    PLOT_BOARD_NO_SUCH(
            "plot.board.no-such", "<etag:'ERROR'> <body>No board called <value><name><body> stands anywhere."),
    PLOT_BOARD_UNKNOWN(
            "plot.board.unknown",
            "<etag:'ERROR'> <body>There is no board called <value><input><body>. Try <value>rating<body>,"
                    + " <value>trending<body>, <value>visits<body>, <value>tips<body> or <value>level<body>."),
    CONTEST_RESULT_ANNOUNCED(
            "contest.result.announced", "<tag:'PLOTS'> <body><value><who><body> won <value><contest><body>."),
    CONTEST_RESULT_PAID(
            "contest.result.paid",
            "<tag:'PLOTS'> <body>Your prize for place <value><place><body> in <value><contest><body>: <value><amount><body>."),
    CONTEST_RESULT_PAID_LATE(
            "contest.result.paid-late",
            "<tag:'PLOTS'> <body>You were away when <value><contest><body> closed. Your prize for place"
                    + " <value><place><body> is here: <value><amount><body>."),
    CONTEST_RESULT_PLACED(
            "contest.result.placed",
            "<tag:'PLOTS'> <body>You finished in place <value><place><body> in <value><contest><body>."),
    CONTEST_HEADER("contest.header", "<h:'Contests'>"),
    CONTEST_NONE("contest.none", "<dim>nothing is running"),
    CONTEST_LINE("contest.line", "<value><contest><dim> (<muted><id><dim>) <standing>"),
    CONTEST_STANDING_RUNNING("contest.standing.running", "<value><phase><dim>, <value><left><dim> left"),
    CONTEST_STANDING_OVER("contest.standing.over", "<value><phase>"),
    CONTEST_NO_SUCH("contest.no-such", "<etag:'ERROR'> <body>There is no contest called <value><input><body>."),
    CONTEST_TOUR_SHUT(
            "contest.tour.shut",
            "<etag:'ERROR'> <body>The entries you have left to judge are closed to you. Try again later."),
    CONTEST_NONE_JUDGED("contest.none-judged", "<etag:'ERROR'> <body>No contest is being judged right now."),
    CONTEST_SEVERAL_JUDGED(
            "contest.several-judged",
            "<etag:'ERROR'> <body>Several contests are being judged: <value><contests><body>. Name the one you mean."),
    CONTEST_INFO_NAME("contest.info.name", "<accent><contest>"),
    CONTEST_INFO_THEME("contest.info.theme", "<muted>theme<body>  <value><theme>"),
    CONTEST_INFO_THEME_HIDDEN("contest.info.theme-hidden", "<muted>theme<body>  <dim>kept back until building opens"),
    CONTEST_INFO_PHASE("contest.info.phase", "<muted>now<body>  <standing>"),
    CONTEST_INFO_ENTRY("contest.info.entry", "<muted>entry<body>  <value><mode>"),
    CONTEST_INFO_ENTRY_FEE("contest.info.entry-fee", "<muted>entry<body>  <value><mode><dim>, <value><fee>"),
    CONTEST_INFO_JUDGING(
            "contest.info.judging",
            "<muted>judged<body>  <value><public><body>% by everybody, <value><jury><body>% by a jury"),

    CONTEST_EDITOR_TITLE("contest.editor.title", "<contest>"),
    CONTEST_EDITOR_VALUE("contest.editor.value", "<muted>now<body>  <value><shown>"),
    CONTEST_EDITOR_BACK("contest.editor.back", "<accent>« Back"),
    CONTEST_EDITOR_DELETE("contest.editor.delete", "<bad>Delete this contest"),
    CONTEST_EDITOR_DELETE_CONFIRM("contest.editor.delete-confirm", "<bad>Delete this contest?"),
    CONTEST_EDITOR_DELETED(
            "contest.editor.deleted",
            "<tag:'PLOTS'> <body><value><contest><body> is gone. What it paid out is still kept."),
    CONTEST_EDITOR_NOT_WRITTEN(
            "contest.editor.not-written",
            "<etag:'ERROR'> <body><value><contest><body> could not be written. The console holds the reason."),
    CONTEST_EDITOR_NAME("contest.editor.name", "Name"),
    CONTEST_EDITOR_NAME_PROMPT("contest.editor.name-prompt", "<body>Type the name a player reads."),
    CONTEST_EDITOR_THEME("contest.editor.theme", "Theme"),
    CONTEST_EDITOR_THEME_PROMPT("contest.editor.theme-prompt", "<body>Type what they are building."),
    CONTEST_EDITOR_DESCRIPTION("contest.editor.description", "Description"),
    CONTEST_EDITOR_DESCRIPTION_PROMPT("contest.editor.description-prompt", "<body>Type the longer words."),
    CONTEST_EDITOR_HIDE_THEME("contest.editor.hide-theme", "Keep the theme back until building opens"),
    CONTEST_EDITOR_HIDE_BUILDER("contest.editor.hide-builder", "Judge without the builder's name"),
    CONTEST_EDITOR_ENTRY_MODE("contest.editor.entry-mode", "What an entrant enters with"),
    CONTEST_EDITOR_ENTRY_MODE_VALUE("contest.editor.entry-mode-value", "<mode>"),
    CONTEST_EDITOR_ENTRY_MODE_ONE(
            "contest.editor.entry-mode-one",
            "<tag:'PLOTS'> <body>Entrants bring their own plot. Handing each a fresh one needs a pool of ground,"
                    + " which is written in the contest's file."),
    CONTEST_EDITOR_CAPACITY("contest.editor.capacity", "How many may enter"),
    CONTEST_EDITOR_BUILDING("contest.editor.building", "Hours of building"),
    CONTEST_EDITOR_LOCKED("contest.editor.locked", "Hours locked before judging"),
    CONTEST_EDITOR_JUDGING("contest.editor.judging", "Hours of judging"),
    CONTEST_EDITOR_REPEAT("contest.editor.repeat", "How often it comes round"),
    CONTEST_EDITOR_FEE("contest.editor.fee", "What it costs to enter"),
    CONTEST_EDITOR_FEE_PROMPT(
            "contest.editor.fee-prompt", "<body>Type an amount and a currency, like 32 diamonds. Zero is free."),
    CONTEST_EDITOR_PUBLIC_SHARE("contest.editor.public-share", "Percent of the score the public decides"),
    CONTEST_EDITOR_STOOD_FOR("contest.editor.stood-for", "Seconds a voter spends in an entry first"),
    CONTEST_EDITOR_JURY_PERMISSION("contest.editor.jury-permission", "The node that makes a judge"),
    CONTEST_EDITOR_JURY_PERMISSION_PROMPT(
            "contest.editor.jury-permission-prompt", "<body>Type the node, or nothing for none."),
    CONTEST_EDITOR_AFTERWARDS("contest.editor.afterwards", "What becomes of the plots afterwards"),
    CONTEST_EDITOR_YES("contest.editor.yes", "yes"),
    CONTEST_EDITOR_NO("contest.editor.no", "no"),

    WORLD_EDITOR_TITLE("world.editor.title", "<world>"),
    WORLD_EDITOR_VALUE("world.editor.value", "<muted>now<body>  <value><shown>"),
    WORLD_EDITOR_BACK("world.editor.back", "<accent>« Back"),
    WORLD_EDITOR_NO_SUCH(
            "world.editor.no-such", "<etag:'ERROR'> <body>There are no plots in a world called <value><world><body>."),
    WORLD_EDITOR_MAX_PLOTS("world.editor.max-plots", "Plots one player may hold here"),
    WORLD_EDITOR_STARTER("world.editor.starter", "The layout a new plot starts with"),
    WORLD_EDITOR_STARTER_PROMPT(
            "world.editor.starter-prompt", "<body>Type the name of a kept layout, or nothing for bare ground."),
    WORLD_EDITOR_PRICE_FIRST("world.editor.price-first", "What the first plot costs"),
    WORLD_EDITOR_PRICE_FIRST_PROMPT("world.editor.price-first-prompt", "<body>Type an amount. Zero is free."),
    WORLD_EDITOR_PRICE_STEP("world.editor.price-step", "What each plot after it adds"),
    WORLD_EDITOR_PRICE_STEP_PROMPT("world.editor.price-step-prompt", "<body>Type an amount."),
    WORLD_EDITOR_PRICE_CURVE("world.editor.price-curve", "How the price climbs"),
    WORLD_EDITOR_PRICE_CURRENCY("world.editor.price-currency", "Which money it is priced in"),
    WORLD_EDITOR_PRICE_CURRENCY_PROMPT(
            "world.editor.price-currency-prompt",
            "<body>Type a currency from currencies.conf, or nothing for the first one."),
    WORLD_EDITOR_REFUND("world.editor.refund", "Per cent given back when a plot is handed in"),
    WORLD_EDITOR_ENTITY_DEFAULT("world.editor.entity-default", "How many of one kind may stand on a plot"),
    WORLD_EDITOR_ENTITY_TOTAL("world.editor.entity-total", "How many things in all may stand on a plot"),
    WORLD_EDITOR_GAME_MODE("world.editor.game-mode", "The game mode this world puts people into"),
    WORLD_EDITOR_VISIT_POLICY("world.editor.visit-policy", "Who may visit a new plot here"),
    WORLD_EDITOR_GUARD_EDITS("world.editor.guard-edits", "Hold a world editor's edits inside the plot"),
    WORLD_EDITOR_WALLS_EDITABLE("world.editor.walls-editable", "Let owners break and build on a plot's wall"),
    WORLD_EDITOR_YES("world.editor.yes", "yes"),
    WORLD_EDITOR_NO("world.editor.no", "no"),

    WORLD_GAME_MODE_SET("world.game-mode.set", "<tag:'PLOTS'> <body>This world builds in <value><mode><body>."),
    WORLD_GAME_MODE_RESTORED("world.game-mode.restored", "<tag:'PLOTS'> <body>You are back in <value><mode><body>."),

    PLOT_SESSION_RUNNING(
            "plot.session.running",
            "<tag:'PLOTS'> <body>Open for <value><left><body> more minutes, with <value><guests><body>" + " building."),

    PLOT_SNAPSHOT_TAKING("plot.snapshot.taking", "<tag:'PLOTS'> <body>Taking a picture of <value><plot><body>."),
    PLOT_SNAPSHOT_TAKEN(
            "plot.snapshot.taken",
            "<tag:'PLOTS'> <body>Taken. It is number <value><index><body> of the <value><count><body> kept."),
    PLOT_SNAPSHOT_FAILED("plot.snapshot.failed", "<etag:'ERROR'> <body>The picture could not be taken or written."),
    PLOT_SNAPSHOT_NONE("plot.snapshot.none", "<tag:'PLOTS'> <body>This plot has no pictures kept."),
    PLOT_SNAPSHOT_HEADER("plot.snapshot.header", "<h:'Pictures of this plot'>"),
    PLOT_SNAPSHOT_LINE("plot.snapshot.line", "<value><index><dim>. <body><when><dim>, <size>, <muted><name>"),
    PLOT_SNAPSHOT_UNKNOWN(
            "plot.snapshot.unknown", "<etag:'ERROR'> <body>There is no picture called <value><name><body>."),
    PLOT_SNAPSHOT_ASK(
            "plot.snapshot.ask",
            "<warn>This puts <value><name><warn>, taken <value><when><warn>, back over everything on this plot now, and cannot be undone. Type <value><command><warn> again within 15 seconds to go ahead."),
    PLOT_SNAPSHOT_RESTORING(
            "plot.snapshot.restoring", "<tag:'PLOTS'> <body>Putting <value><name><body> back. This takes a moment."),

    PLOT_FLAG_SET("plot.flag.set", "<tag:'PLOTS'> <body><value><flag><body> is now <value><state><body> here."),
    PLOT_FLAG_CLEARED(
            "plot.flag.cleared",
            "<tag:'PLOTS'> <body><value><flag><body> follows this world again, which is <value><state><body>."),
    PLOT_FLAG_LOCKED(
            "plot.flag.locked", "<etag:'ERROR'> <body>This world does not let a plot change <value><flag><body>."),
    PLOT_FLAG_UNKNOWN("plot.flag.unknown", "<etag:'ERROR'> <body><value><input><body> is not a flag."),
    PLOT_FLAG_UNKNOWN_VALUE(
            "plot.flag.unknown-value",
            "<etag:'ERROR'> <body><value><input><body> is not a value. Write on, off, or default to follow the world."),
    PLOT_FLAG_HEADER("plot.flag.header", "<h:'The flags here'>"),
    PLOT_FLAG_ON("plot.flag.on", "<good>on <body> <value><flag><dim> <key>, <source>"),
    PLOT_FLAG_OFF("plot.flag.off", "<bad>off<body> <value><flag><dim> <key>, <source>"),
    PLOT_FLAG_ON_WORD("plot.flag.on-word", "on"),
    PLOT_FLAG_OFF_WORD("plot.flag.off-word", "off"),
    PLOT_FLAG_FROM_PLOT("plot.flag.from-plot", "set here"),
    PLOT_FLAG_FROM_WORLD("plot.flag.from-world", "from the world"),
    PLOT_FLAG_FROM_LOCK("plot.flag.from-lock", "locked by the world"),

    REFUSED_ON_ROAD("refused.road", "<etag:'ERROR'> <body>This is a road. Nobody builds here."),
    REFUSED_UNCLAIMED("refused.unclaimed", "<etag:'ERROR'> <body>Nobody owns this plot. Claim it first."),
    REFUSED_NOT_TRUSTED("refused.not-trusted", "<etag:'ERROR'> <body>This plot belongs to <value><owner><body>."),
    REFUSED_EDIT(
            "refused.edit",
            "<etag:'ERROR'> <body>Your edit stopped at the edge of what you may build on. Everything inside"
                    + " it was written."),
    REFUSED_BANNED("refused.banned", "<etag:'ERROR'> <body>You are not welcome on this plot."),
    REFUSED_FLAG_OFF("refused.flag-off", "<etag:'ERROR'> <body><value><flag><body> is off on this plot."),
    REFUSED_WALL("refused.wall", "<etag:'ERROR'> <body>The wall round a plot belongs to the world. Build inside it."),
    REFUSED_PLOT_FULL("refused.plot-full", "<etag:'ERROR'> <body>This plot is holding as many things as it may."),
    REFUSED_FORBIDDEN_BLOCK(
            "refused.forbidden-block", "<etag:'ERROR'> <body><value><block><body> cannot be placed here."),

    PLOT_UNKNOWN_GRADE(
            "plot.unknown-grade",
            "<etag:'ERROR'> <body><value><input><body> is not a grade. Try <value><allowed><body>."),

    LANGUAGE_CURRENT("language.current", "<tag:'PLOTS'> <body>You read this in <value><language><body>."),
    LANGUAGE_CHOICES("language.choices", "<tag:'PLOTS'> <body>You may read it in <value><languages><body>."),
    LANGUAGE_CHANGED("language.changed", "<tag:'PLOTS'> <body>You now read this in <value><language><body>."),
    LANGUAGE_ALREADY("language.already", "<tag:'PLOTS'> <body>You already read this in <value><language><body>."),
    LANGUAGE_RESET("language.reset", "<tag:'PLOTS'> <body>You no longer have a language of your own."),
    LANGUAGE_SEPARATOR("language.separator", "<dim>, "),
    LANGUAGE_UNKNOWN(
            "language.unknown",
            "<etag:'ERROR'> <body>This server has no <value><input><body>. It has <value><languages><body>."),
    LANGUAGE_FORCED(
            "language.forced",
            "<etag:'ERROR'> <body>This server reads one language, and it is <value><language><body>."),
    LANGUAGE_SET_PLAYER(
            "language.set-player", "<tag:'PLOTS'> <value><player><body> now reads <value><language><body>."),
    LANGUAGE_SET_PLAYER_AWAY(
            "language.set-player-away",
            "<tag:'PLOTS'> <value><player><body> is away and reads <value><language><body> from their next join."),
    LANGUAGE_RESET_PLAYER(
            "language.reset-player", "<tag:'PLOTS'> <value><player><body> no longer has a language of their own."),
    LANGUAGE_RESET_PLAYER_AWAY(
            "language.reset-player-away",
            "<tag:'PLOTS'> <value><player><body> is away, and their language is cleared at their next join."),
    LANGUAGE_FORCED_ANYWAY(
            "language.forced-anyway",
            "<tag:'PLOTS'> <body>It is kept, and everyone reads <value><language><body> while that is forced."),
    LANGUAGE_UNKNOWN_PLAYER(
            "language.unknown-player", "<etag:'ERROR'> <body>Nobody called <value><input><body> has played here."),

    COMMAND_NO_PERMISSION("command.no-permission", "<etag:'ERROR'> <body>You do not have permission to do that."),

    COMMAND_PLAYER_ONLY("command.player-only", "<etag:'ERROR'> <body>Only a player can run this command."),
    COMMAND_INVALID_VALUE(
            "command.invalid-value",
            "<etag:'ERROR'> <body><value><input><body> is not a valid <value><argument><body>."),
    COMMAND_INVALID_VALUE_WHY(
            "command.invalid-value-why",
            "<etag:'ERROR'> <body><value><input><body> is not a valid <value><argument><body>: <subtext><reason>"),
    COMMAND_NOT_ONE_OF(
            "command.not-one-of",
            "<etag:'ERROR'> <body><value><input><body> is not a valid <value><argument><body>. Try one of <value><allowed><body>."),
    COMMAND_INVALID_ARGUMENT("command.invalid-argument", "<etag:'ERROR'> <body><detail>"),
    COMMAND_BAD_ARGUMENT("command.bad-argument", "<etag:'ERROR'> <body>That argument is not valid."),
    COMMAND_INTERNAL_ERROR(
            "command.internal-error",
            "<etag:'ERROR'> <body>Something went wrong while running this command. The console holds the reason."),
    COMMAND_ON_COOLDOWN(
            "command.on-cooldown", "<etag:'ERROR'> <body>Wait <value><time><body> before you use this again."),
    COMMAND_USAGE_HEADER("command.usage-header", "<h:'Usage'>"),
    COMMAND_HELP_HEADER(
            "command.help-header", "<h:'Help'> <dim>/<value><command> <dim>(<value><page><dim>/<value><pages><dim>)"),
    COMMAND_HELP_ENTRY("command.help-entry", "<value>/<command><dim><arguments> • <subtext><description>"),
    COMMAND_HELP_ENTRY_BARE("command.help-entry-bare", "<value>/<command><dim><arguments>"),
    COMMAND_HELP_FILL_HINT("command.help-fill-hint", "<subtext>Click to write this command."),
    COMMAND_HELP_PAGE_HINT("command.help-page-hint", "<subtext>Page <value><page>"),
    COMMAND_HELP_PREVIOUS("command.help-previous", "<value>« previous"),
    COMMAND_HELP_NEXT("command.help-next", "<value>next »"),

    PLOT_FOLLOW_STARTED("plot.follow.started", "<tag:'PLOTS'> <body>You now follow <value><player><body>."),
    PLOT_FOLLOW_STOPPED("plot.follow.stopped", "<tag:'PLOTS'> <body>You no longer follow <value><player><body>."),
    PLOT_FOLLOW_ALREADY("plot.follow.already", "<etag:'ERROR'> <body>You already follow <value><player><body>."),
    PLOT_FOLLOW_NOT_FOLLOWING(
            "plot.follow.not-following", "<etag:'ERROR'> <body>You do not follow <value><player><body>."),
    PLOT_FOLLOW_YOURSELF("plot.follow.yourself", "<etag:'ERROR'> <body>You were there when you built it."),
    PLOT_FOLLOW_TOO_MANY(
            "plot.follow.too-many", "<etag:'ERROR'> <body>You follow <value><most><body> builders already."),
    PLOT_FOLLOW_MUTED("plot.follow.muted", "<tag:'PLOTS'> <body>You will hear nothing from <value><player><body>."),
    PLOT_FOLLOW_UNMUTED("plot.follow.unmuted", "<tag:'PLOTS'> <body>You will hear from <value><player><body> again."),
    PLOT_FOLLOW_HEADER("plot.follow.header", "<h:'Who you follow'>"),
    PLOT_FOLLOW_LINE("plot.follow.line", "<body>- <value><player>"),
    PLOT_FOLLOW_LINE_MUTED("plot.follow.line-muted", "<dim>- <player> (muted)"),
    PLOT_FOLLOW_NONE("plot.follow.none", "<dim>nobody yet"),

    PLOT_SALE_LISTED(
            "plot.sale.listed",
            "<tag:'PLOTS'> <body>This plot is up for <value><price><body>. Take the sign down with"
                    + " <value>/plot sell cancel<body>."),
    PLOT_SALE_UNLISTED("plot.sale.unlisted", "<tag:'PLOTS'> <body>The sign is down."),
    PLOT_SALE_NOT_FOR_SALE("plot.sale.not-for-sale", "<etag:'ERROR'> <body>This plot is not for sale."),
    PLOT_SALE_NOT_READY(
            "plot.sale.not-ready",
            "<etag:'ERROR'> <body>This plot is for sale, and <value><currency><body> cannot be used on this server"
                    + " yet. Tell an operator."),
    PLOT_SALE_SELLER_AWAY(
            "plot.sale.seller-away",
            "<etag:'ERROR'> <body>The seller is not online, and <value><currency><body> cannot reach them. Nothing"
                    + " was taken."),
    PLOT_SALE_SELLER_UNPAID(
            "plot.sale.seller-unpaid",
            "<etag:'ERROR'> <body>The seller could not be paid, so the plot stayed theirs and your"
                    + " <value><price><body> is back."),
    PLOT_SALE_STUCK(
            "plot.sale.stuck",
            "<etag:'ERROR'> <body>The seller could not be paid and your <value><price><body> did not come"
                    + " back. Tell an operator."),
    PLOT_SALE_YOUR_OWN("plot.sale.your-own", "<etag:'ERROR'> <body>You are looking at your own sign."),
    PLOT_SALE_AT_LIMIT(
            "plot.sale.at-limit",
            "<etag:'ERROR'> <body>You already hold as many plots as you may: <value><limit><body>."),
    PLOT_SALE_NOT_ENOUGH(
            "plot.sale.not-enough", "<etag:'ERROR'> <body>This plot costs <value><price><body>. Nothing was taken."),
    PLOT_SALE_BOUGHT(
            "plot.sale.bought",
            "<tag:'PLOTS'> <body><value><plot><body> is yours for <value><price><body>. Everything on it came with it."),
    PLOT_SALE_SOLD(
            "plot.sale.sold",
            "<tag:'PLOTS'> <body><value><player><body> bought <value><plot><body> for <value><price><body>."),
    PLOT_SALE_PRICE_UNREADABLE(
            "plot.sale.price-unreadable", "<etag:'ERROR'> <body>A price is a number, such as <value>250<body>."),
    PLOT_SALE_NO_SUCH_CURRENCY(
            "plot.sale.no-such-currency", "<etag:'ERROR'> <body>This server has no money called <value><input><body>."),
    PLOT_SALE_NO_CURRENCY(
            "plot.sale.no-currency",
            "<etag:'ERROR'> <body>This server has no money to put a price in. Tell an operator."),

    PLOT_SLOT_HELD(
            "plot.slot.held",
            "<tag:'PLOTS'> <body>Extra plots bought: <value><held><body>. Plots held: <value><owned><body>, limit: <value><limit><body>."),
    PLOT_SLOT_NEXT("plot.slot.next", "<body>The next costs <value><price><body>."),
    PLOT_SLOT_NO_LIMIT("plot.slot.no-limit", "none"),
    PLOT_SLOT_NOT_FOR_SALE("plot.slot.not-for-sale", "<dim>This server does not sell more."),
    PLOT_SLOT_NOT_READY(
            "plot.slot.not-ready",
            "<etag:'ERROR'> <body>They are for sale, and <value><currency><body> cannot be used on this server"
                    + " yet. Tell an operator."),
    PLOT_SLOT_BOUGHT(
            "plot.slot.bought",
            "<tag:'PLOTS'> <body>Room for one more. You have bought <value><held><body>, and it cost"
                    + " <value><price><body>."),
    PLOT_SLOT_AT_LIMIT("plot.slot.at-limit", "<etag:'ERROR'> <body>Nobody buys more than <value><most><body>."),
    PLOT_SLOT_NOT_ENOUGH(
            "plot.slot.not-enough", "<etag:'ERROR'> <body>That costs <value><price><body>. Nothing was taken."),

    PLOT_ITEM_TAKEN(
            "plot.item.taken",
            "<etag:'ERROR'> <body>That item was taken: <value><rule><body>. It would have crashed" + " somebody."),

    PLOT_TEMPLATE_HEADER("plot.template.header", "<h:'Layouts you can put down'>"),
    PLOT_TEMPLATE_LINE("plot.template.line", "<body>- <value><name>"),
    PLOT_TEMPLATE_NONE("plot.template.none", "<dim>the operator keeps none"),
    PLOT_TEMPLATE_SAVED("plot.template.saved", "<tag:'PLOTS'> <body>Kept as <value><name><body>."),
    PLOT_TEMPLATE_APPLYING(
            "plot.template.applying",
            "<tag:'PLOTS'> <body>Photographing what is here, then putting <value><name><body> down."),
    PLOT_TEMPLATE_APPLIED("plot.template.applied", "<tag:'PLOTS'> <body>Down. Blocks changed: <value><changed><body>."),
    PLOT_TEMPLATE_NO_SUCH(
            "plot.template.no-such", "<etag:'ERROR'> <body>There is no layout called <value><input><body>."),
    PLOT_TEMPLATE_BAD_NAME(
            "plot.template.bad-name",
            "<etag:'ERROR'> <body>A name is letters, numbers, hyphens and underscores. Not" + " <value><input><body>."),
    PLOT_TEMPLATE_FAILED("plot.template.failed", "<etag:'ERROR'> <body>That did not work. Nothing was changed."),

    PLOT_VISIT_ACROSS(
            "plot.visit.across", "<tag:'PLOTS'> <body>That build is on <value><server><body>. Taking you over."),
    PLOT_VISIT_NOWHERE(
            "plot.visit.nowhere", "<etag:'ERROR'> <body>No server on this network has that world right now."),

    PLOT_MERGE_JOINED(
            "plot.merge.joined", "<tag:'PLOTS'> <body>Joined. This is <value><size><body> plots held as one now."),
    PLOT_MERGE_PARTED(
            "plot.merge.parted",
            "<tag:'PLOTS'> <body>Separate again. What you built across the seam is still standing."),
    PLOT_MERGE_ALREADY_ONE("plot.merge.already-one", "<dim>these are already one plot."),
    PLOT_MERGE_NOT_MERGED("plot.merge.not-merged", "<etag:'ERROR'> <body>This plot is not merged with anything."),
    PLOT_MERGE_NOT_THEIRS(
            "plot.merge.not-theirs",
            "<etag:'ERROR'> <body>You own one of these and not the other. A merge needs both."),
    PLOT_MERGE_TOO_MANY("plot.merge.too-many", "<etag:'ERROR'> <body>You may hold <value><most><body> plots as one."),
    PLOT_MERGE_UNKNOWN_SIDE(
            "plot.merge.unknown-side",
            "<etag:'ERROR'> <body>Which way: <value>north<body>, <value>south<body>, <value>east<body> or"
                    + " <value>west<body>."),
    PLOT_MERGE_WORKING("plot.merge.working", "<tag:'PLOTS'> <body>Taking the road out."),

    PLOT_RENT_OFFERED(
            "plot.rent.offered",
            "<tag:'PLOTS'> <body>This plot is up to rent at <value><price><body> for <value><period><body>."),
    PLOT_RENT_WITHDRAWN(
            "plot.rent.withdrawn",
            "<tag:'PLOTS'> <body>The sign is down. Anybody renting it now keeps what they paid for."),
    PLOT_RENT_NOT_FOR_RENT("plot.rent.not-for-rent", "<etag:'ERROR'> <body>This plot is not up to rent."),
    PLOT_RENT_NOT_READY(
            "plot.rent.not-ready",
            "<etag:'ERROR'> <body>This plot is up to rent, and <value><currency><body> cannot be used on this"
                    + " server yet. Tell an operator."),
    PLOT_RENT_OWNER_UNPAID(
            "plot.rent.owner-unpaid",
            "<etag:'ERROR'> <body>The owner could not be paid, so nothing was let and your"
                    + " <value><price><body> is back."),
    PLOT_RENT_STUCK(
            "plot.rent.stuck",
            "<etag:'ERROR'> <body>The owner could not be paid and your <value><price><body> did not come"
                    + " back. Tell an operator."),
    PLOT_RENT_YOUR_OWN("plot.rent.your-own", "<etag:'ERROR'> <body>You build here already."),
    PLOT_RENT_ALREADY_LET(
            "plot.rent.already-let", "<etag:'ERROR'> <body>Somebody is renting this until <value><until><body>."),
    PLOT_RENT_NOT_ENOUGH(
            "plot.rent.not-enough", "<etag:'ERROR'> <body>That costs <value><price><body>. Nothing was taken."),
    PLOT_RENT_TAKEN(
            "plot.rent.taken",
            "<tag:'PLOTS'> <body>You may build on <value><plot><body> for <value><left><body>. The build stays whatever happens next."),
    PLOT_RENT_RENEWED(
            "plot.rent.renewed",
            "<tag:'PLOTS'> <body>Another period on <value><plot><body>. You have <value><left><body>."),
    PLOT_RENT_PERIOD_UNREADABLE(
            "plot.rent.period-unreadable",
            "<etag:'ERROR'> <body>A period is a number of days, such as <value>7<body>."),
    PLOT_RENT_MINE_HEADER("plot.rent.mine.header", "<h:'What you are renting'>"),
    PLOT_RENT_MINE_LINE("plot.rent.mine.line", "<value><plot><dim> for another <value><left>"),
    PLOT_RENT_MINE_NONE("plot.rent.mine.none", "<dim>nothing right now"),

    SHOP_HEADER("shop.header", "<h:'What you may put on a plot'>"),
    SHOP_NONE("shop.none", "<dim>the operator sells none of these"),
    SHOP_LINE_FREE("shop.line.free", "<body>- <value><id><dim> <word>"),
    SHOP_LINE_OWNED("shop.line.owned", "<good>- <value><id><dim> <word> (yours)"),
    SHOP_LINE_GRANTED("shop.line.granted", "<good>- <value><id><dim> <word> (granted)"),
    SHOP_LINE_FOR_SALE("shop.line.for-sale", "<body>- <value><id><dim> <word> for <value><price>"),
    SHOP_LINE_LOCKED("shop.line.locked", "<dim>- <id> <word> (not yours)"),
    SHOP_NO_SUCH("shop.no-such", "<etag:'ERROR'> <body>There is nothing called <value><input><body> here."),
    SHOP_NOT_FOR_SALE("shop.not-for-sale", "<etag:'ERROR'> <body><value><word><body> is not something you can buy."),
    SHOP_BOUGHT(
            "shop.bought",
            "<tag:'PLOTS'> <body><value><word><body> is yours for good, on every plot you hold. It cost"
                    + " <value><price><body>."),
    SHOP_ALREADY_YOURS("shop.already-yours", "<dim><word> is already yours. Nothing was taken."),
    SHOP_ALREADY_USABLE(
            "shop.already-usable",
            "<tag:'PLOTS'> <body><value><word><body> is yours to use already, and costs nothing. Right click puts it on"
                    + " the plot you opened this over."),
    MENU_SHOP_COST_FREE("menu.shop.cost.free", "free"),
    MENU_SHOP_COST_NONE("menu.shop.cost.none", "not sold"),
    MENU_SHOP_STANDING_OWNED("menu.shop.standing.owned", "yours"),
    MENU_SHOP_STANDING_GRANTED("menu.shop.standing.granted", "given to you"),
    MENU_SHOP_STANDING_FREE("menu.shop.standing.free", "free to all"),
    MENU_SHOP_STANDING_FOR_SALE("menu.shop.standing.for-sale", "for sale"),
    MENU_SHOP_STANDING_LOCKED("menu.shop.standing.locked", "not for you"),
    SHOP_NOT_ENOUGH("shop.not-enough", "<etag:'ERROR'> <body>That costs <value><price><body>. Nothing was taken."),
    SHOP_CANNOT_BE_PAID(
            "shop.cannot-be-paid",
            "<etag:'ERROR'> <body>This server cannot take <value><currency><body> yet. Tell an operator."),
    SHOP_NOT_ON_A_PLOT("shop.not-on-a-plot", "<etag:'ERROR'> <body>Stand on a plot of yours to put that on it."),
    SHOP_OWNED_HEADER("shop.owned.header", "<h:'What you have bought'>"),
    SHOP_OWNED_LINE("shop.owned.line", "<body>- <value><word><dim> <kind>, <id>"),
    SHOP_OWNED_NONE("shop.owned.none", "<dim>nothing yet"),

    PLOT_FEEL_SET("plot.feel.set", "<tag:'PLOTS'> <body>This plot's <value><kind><body> is <value><choice><body>."),
    PLOT_FEEL_CLEARED(
            "plot.feel.cleared", "<tag:'PLOTS'> <body>This plot's <value><kind><body> follows the world again."),
    PLOT_FEEL_UNCHANGED("plot.feel.unchanged", "<dim>it was already."),
    PLOT_FEEL_NOT_ON_OFFER(
            "plot.feel.not-on-offer",
            "<etag:'ERROR'> <body>There is no <value><kind><body> called <value><input><body> you may use."),
    PLOT_FEEL_UNKNOWN_KIND(
            "plot.feel.unknown-kind",
            "<etag:'ERROR'> <body>A plot has a <value>music<body>, an <value>ambience<body>, a"
                    + " <value>time<body> and a <value>weather<body>."),
    PLOT_FEEL_HEADER("plot.feel.header", "<h:'What you may choose'>"),
    PLOT_FEEL_LINE("plot.feel.line", "<body>- <value><id><dim> <word>"),
    PLOT_FEEL_NONE("plot.feel.none", "<dim>the operator offers none"),
    PLOT_OUTLINE_SHOWN("plot.outline.shown", "<tag:'PLOTS'> <body>There is the edge."),

    PLOT_REDSTONE_PAUSED(
            "plot.redstone.paused",
            "<etag:'ERROR'> <body>The redstone on <value><plot><body> was running too fast and has been"
                    + " switched off for a moment."),
    PLOT_REDSTONE_STAFF(
            "plot.redstone.staff",
            "<tag:'PLOTS'> <body>The redstone on <value><plot><body> was switched off for running too" + " fast."),

    PLOT_PINNED("plot.showcase.pinned", "<tag:'PLOTS'> <body><value><plot><body> is pinned in the gallery."),
    PLOT_UNPINNED("plot.showcase.unpinned", "<tag:'PLOTS'> <body><value><plot><body> is off the pinned row."),
    PLOT_SPONSORED(
            "plot.showcase.sponsored",
            "<tag:'PLOTS'> <body><value><plot><body> is in the sponsored row for <value><hours><body> hours."),
    PLOT_SPONSOR_OFFER(
            "plot.showcase.offer",
            "<tag:'PLOTS'> <body>A sponsored place costs <value><price><body> for <value><hours><body> hours."
                    + " <value><free><body> left."),
    PLOT_SPONSOR_NOT_FOR_SALE(
            "plot.showcase.not-for-sale", "<etag:'ERROR'> <body>No sponsored place is for sale here."),
    PLOT_SPONSOR_NOT_READY(
            "plot.showcase.not-ready",
            "<etag:'ERROR'> <body>A sponsored place is for sale, and <value><currency><body> cannot be used on"
                    + " this server yet. Tell an operator."),
    PLOT_SPONSOR_NOT_ENOUGH(
            "plot.showcase.not-enough", "<etag:'ERROR'> <body>A sponsored place costs <value><price><body>."),
    PLOT_SPONSOR_ROW_FULL(
            "plot.showcase.row-full",
            "<etag:'ERROR'> <body>All <value><slots><body> sponsored places are taken. Try again later."),
    PLOT_SHOWCASE_ALREADY("plot.showcase.already", "<etag:'ERROR'> <body><value><plot><body> is already in that row."),
    PLOT_SHOWCASE_FULL(
            "plot.showcase.full", "<etag:'ERROR'> <body>All <value><slots><body> places in that row are taken."),
    PLOT_SHOWCASE_OFF("plot.showcase.off", "<etag:'ERROR'> <body>That row is switched off on this server."),

    CONTEST_BAR(
            "contest.bar", "<accent><contest></accent> <dim>- <body><phase></body> <dim>ends in <value><left></value>"),

    CONTEST_GROUND_GIVEN(
            "contest.ground.given",
            "<tag:'PLOTS'> <body>Your plot for this contest is <value><plot><body>. Taking you there."),
    CONTEST_GROUND_ALL_TAKEN(
            "contest.ground.all-taken",
            "<etag:'ERROR'> <body>Every plot this contest hands out is taken, so it is full."),
    CONTEST_OWN_PLOT_ONLY(
            "contest.ground.own-plot-only",
            "<etag:'ERROR'> <body>This contest is judged on a build you already own. Stand on it and enter"
                    + " again."),

    PLOT_VIEWING_NONE_FREE(
            "plot.viewing.none-free",
            "<etag:'ERROR'> <body>There is nowhere to show it right now. Try again in a minute."),
    PLOT_VIEWING_NONE_SET_ASIDE(
            "plot.viewing.none-set-aside",
            "<etag:'ERROR'> <body>This server has set no ground aside to show kept builds on. Ask an operator, or"
                    + " use <cta>right click<body> to go where it stood."),
    PLOT_VIEWING_BUILDING("plot.viewing.building", "<tag:'PLOTS'> <body>Putting it up for you."),
    PLOT_VIEWING_READY(
            "plot.viewing.ready",
            "<tag:'PLOTS'> <body>This was built for <value><contest><body>. It stands for <value><minutes><body>"
                    + " minutes."),
    PLOT_VIEWING_GONE("plot.viewing.gone", "<etag:'ERROR'> <body>That build could not be put up. Tell an operator."),

    DOCTOR_HEADER("admin.doctor.header", "<h:'How this plugin is'>"),
    DOCTOR_OK("admin.doctor.ok", "<good>ok<body>  <value><check><body>: <subtext><said>"),
    DOCTOR_WARN("admin.doctor.warn", "<warn>warn<body>  <value><check><body>: <subtext><said>"),
    DOCTOR_FAIL("admin.doctor.fail", "<bad>fail<body>  <value><check><body>: <subtext><said>"),
    DOCTOR_WELL("admin.doctor.well", "<tag:'PLOTS'> <body>Everything answered."),
    DOCTOR_UNWELL(
            "admin.doctor.unwell",
            "<etag:'ERROR'> <body>Something is wrong above. The console carries the whole of it."),
    DOCTOR_WORLD_EDITS_HELD(
            "admin.doctor.world-edits.held",
            "<editor> is here; <guarded> of <worlds> worlds keep its edits inside the plot"),
    DOCTOR_WORLD_EDITS_ABSENT("admin.doctor.world-edits.absent", "no world editor is installed"),
    DOCTOR_GALLERY_ROWS_TAKEN(
            "admin.doctor.gallery-rows.taken",
            "pinned <pinned> of <pinned-slots>, sponsored <sponsored> of <sponsored-slots>"),
    DOCTOR_GALLERY_ROWS_NOT_READY("admin.doctor.gallery-rows.not-ready", "not built yet"),
    DOCTOR_GENERATING_AHEAD_PROGRESS(
            "admin.doctor.generating-ahead.progress",
            "chunks done: <worlds>; stopped by staff: <stopped>; waiting for the server: <waiting>"),
    DOCTOR_SHOP_OFFERS_UNUSABLE(
            "admin.doctor.shop-offers.unusable",
            "<named> are on sale, but no world offers them, so a buyer gets nothing"),
    DOCTOR_WORLD_SHAPES_CHANGED(
            "admin.doctor.world-shapes.changed",
            "the size of <named> was changed after it was generated, so the old size stays; a new size needs a new world"),
    DOCTOR_CHECK_CONFIGURATION("admin.doctor.check.configuration", "configuration"),
    DOCTOR_CHECK_WORLDS("admin.doctor.check.worlds", "worlds"),
    DOCTOR_CHECK_WORLD_SHAPES("admin.doctor.check.world-shapes", "world layouts"),
    DOCTOR_CHECK_SHOP_OFFERS("admin.doctor.check.shop-offers", "shop offers"),
    DOCTOR_CHECK_WHAT_IS_HELD("admin.doctor.check.what-is-held", "waiting work"),
    DOCTOR_CHECK_ESTATE("admin.doctor.check.estate", "network changes"),
    DOCTOR_CHECK_GUESTBOOK_FILTER("admin.doctor.check.guestbook-filter", "guestbook filter"),
    DOCTOR_CHECK_GAME_MODES("admin.doctor.check.game-modes", "game modes"),
    DOCTOR_CHECK_GENERATING_AHEAD("admin.doctor.check.generating-ahead", "world pre-generation"),
    DOCTOR_CHECK_GALLERY_ROWS("admin.doctor.check.gallery-rows", "gallery rows"),
    DOCTOR_CHECK_WORLD_EDITS("admin.doctor.check.world-edits", "world edits"),
    DOCTOR_CHECK_BOARDS_STANDING("admin.doctor.check.boards-standing", "placed leaderboards"),
    DOCTOR_CHECK_HONOURS("admin.doctor.check.honours", "contest wins"),
    DOCTOR_CHECK_STORAGE("admin.doctor.check.storage", "storage"),
    DOCTOR_CHECK_PLOTS("admin.doctor.check.plots", "plots"),
    DOCTOR_CHECK_REDSTONE("admin.doctor.check.redstone", "redstone"),
    DOCTOR_CHECK_WORK("admin.doctor.check.work", "plot work"),
    DOCTOR_CHECK_WINDOWS("admin.doctor.check.windows", "menus"),
    DOCTOR_CHECK_VISITS("admin.doctor.check.visits", "visits"),
    DOCTOR_CHECK_TAGS("admin.doctor.check.tags", "tags"),
    DOCTOR_CHECK_GUESTBOOK("admin.doctor.check.guestbook", "guestbook"),
    DOCTOR_CHECK_CURRENCIES("admin.doctor.check.currencies", "currencies"),
    DOCTOR_CHECK_TIPS("admin.doctor.check.tips", "tips"),
    DOCTOR_CHECK_PLACEHOLDERS("admin.doctor.check.placeholders", "placeholders"),
    DOCTOR_CHECK_SESSIONS("admin.doctor.check.sessions", "building sessions"),
    DOCTOR_CHECK_CONTESTS("admin.doctor.check.contests", "contests"),
    DOCTOR_CHECK_ENTRIES("admin.doctor.check.entries", "contest entries"),
    DOCTOR_CHECK_CONTEST_VOTES("admin.doctor.check.contest-votes", "contest votes"),
    DOCTOR_CHECK_CONTEST_RESULTS("admin.doctor.check.contest-results", "contest results"),
    DOCTOR_CHECK_LEVELS("admin.doctor.check.levels", "levels"),
    DOCTOR_CHECK_REPORTS("admin.doctor.check.reports", "reports"),
    DOCTOR_CHECK_ESTATE_WORLDS("admin.doctor.check.estate-worlds", "network worlds"),
    DOCTOR_CHECK_NETWORK("admin.doctor.check.network", "network"),
    DOCTOR_CHECK_DISCORD("admin.doctor.check.discord", "Discord"),
    DOCTOR_CHECK_SLOTS("admin.doctor.check.slots", "plot slots"),
    DOCTOR_CHECK_CRASH_ITEMS("admin.doctor.check.crash-items", "crash protection"),
    DOCTOR_CHECK_TEMPLATES("admin.doctor.check.templates", "layouts"),
    DOCTOR_CHECK_MERGES("admin.doctor.check.merges", "merges"),
    DOCTOR_CHECK_LETTINGS("admin.doctor.check.lettings", "rentals"),
    DOCTOR_CHECK_MARKET("admin.doctor.check.market", "market"),
    DOCTOR_CHECK_SHOP("admin.doctor.check.shop", "shop"),
    DOCTOR_CHECK_SIGNS("admin.doctor.check.signs", "plot signs"),
    DOCTOR_CHECK_PERSONALITY("admin.doctor.check.personality", "plot moods"),
    DOCTOR_CHECK_CONTEST_BARS("admin.doctor.check.contest-bars", "contest bars"),
    DOCTOR_CHECK_VIEWING("admin.doctor.check.viewing", "display plots"),
    DOCTOR_CHECK_ARCHIVE("admin.doctor.check.archive", "archive"),
    DOCTOR_CHECK_FOLLOWS("admin.doctor.check.follows", "follows"),
    DOCTOR_CONFIGURATION_BAD(
            "admin.doctor.configuration.bad",
            "<plain>config.conf</plain> was not read right: it allows a plot name of <limit> characters"),
    DOCTOR_CONFIGURATION_READ("admin.doctor.configuration.read", "read; a plot name takes up to <limit> characters"),
    DOCTOR_WORLDS_READ("admin.doctor.worlds.read", "<count> read"),
    DOCTOR_WORLDS_ELSEWHERE(
            "admin.doctor.worlds.elsewhere", "none on this server, <elsewhere> on the rest of the network"),
    DOCTOR_WORLDS_NONE("admin.doctor.worlds.none", "no plot world was read, so no plot command works"),
    DOCTOR_WORLD_SHAPES_FINE("admin.doctor.world-shapes.fine", "every world matches its file"),
    DOCTOR_SHOP_OFFERS_ELSEWHERE(
            "admin.doctor.shop-offers.elsewhere", "the worlds these offers are for are on other servers"),
    DOCTOR_SHOP_OFFERS_FINE("admin.doctor.shop-offers.fine", "everything on sale can be used on a plot"),
    DOCTOR_WHAT_IS_HELD_COUNT(
            "admin.doctor.what-is-held.count",
            "<pictures> plots waiting for a picture, <unlocked> unlocked by staff, <followed> players followed"),
    DOCTOR_ESTATE_LAST("admin.doctor.estate.last", "the last change handled here is number <mark>"),
    DOCTOR_ESTATE_ALONE("admin.doctor.estate.alone", "this server is not on a network"),
    DOCTOR_GUESTBOOK_FILTER_FILTERED(
            "admin.doctor.guestbook-filter.filtered", "<plugin> checks notes before they are saved"),
    DOCTOR_GUESTBOOK_FILTER_NONE(
            "admin.doctor.guestbook-filter.none", "no chat filter found, so notes are saved as typed"),
    DOCTOR_GAME_MODES_NONE("admin.doctor.game-modes.none", "no world changes a player's game mode"),
    DOCTOR_GENERATING_AHEAD_NONE("admin.doctor.generating-ahead.none", "no world is being generated in advance"),
    DOCTOR_WORLD_EDITS_REFUSED(
            "admin.doctor.world-edits.refused",
            "FastAsyncWorldEdit refuses every edit in a plot world; set <plain>region-restrictions</plain> to false in its <plain>config.yml</plain>, edits stay inside the plot anyway"),
    DOCTOR_BOARDS_STANDING_NONE("admin.doctor.boards-standing.none", "no leaderboard is placed"),
    DOCTOR_BOARDS_STANDING_PLACED("admin.doctor.boards-standing.placed", "<posts> placed, <lines> lines shown"),
    DOCTOR_HONOURS_NONE("admin.doctor.honours.none", "no plot has won anything yet"),
    DOCTOR_HONOURS_WON("admin.doctor.honours.won", "<plots> plots have won something"),
    DOCTOR_STORAGE_ANSWERED("admin.doctor.storage.answered", "the database answered: <where>"),
    DOCTOR_STORAGE_SILENT("admin.doctor.storage.silent", "the storage did not answer, so nothing can be read or saved"),
    DOCTOR_PLOTS_LOADED("admin.doctor.plots.loaded", "<loaded> loaded"),
    DOCTOR_REDSTONE_WATCHED("admin.doctor.redstone.watched", "<watching> plots watched"),
    DOCTOR_WORK_BUSY("admin.doctor.work.busy", "<busy> plots being changed"),
    DOCTOR_WINDOWS_NONE("admin.doctor.windows.none", "no menu file was read, so no menu can open"),
    DOCTOR_WINDOWS_READ("admin.doctor.windows.read", "<count> read"),
    DOCTOR_VISITS_LOADED("admin.doctor.visits.loaded", "<loaded> loaded"),
    DOCTOR_TAGS_NONE(
            "admin.doctor.tags.none", "no tag was read, so plots cannot be tagged and the gallery has no filter"),
    DOCTOR_TAGS_READ("admin.doctor.tags.read", "<count> read"),
    DOCTOR_GUESTBOOK_LOADED("admin.doctor.guestbook.loaded", "<loaded> loaded"),
    DOCTOR_CURRENCIES_NONE("admin.doctor.currencies.none", "no currency was read, so nothing can be paid"),
    DOCTOR_CURRENCIES_NOT_READY("admin.doctor.currencies.not-ready", "<all> set, none of them ready"),
    DOCTOR_CURRENCIES_READY("admin.doctor.currencies.ready", "<usable> of <all> ready"),
    DOCTOR_TIPS_LOADED("admin.doctor.tips.loaded", "<loaded> loaded"),
    DOCTOR_PLACEHOLDERS_PUBLISHED("admin.doctor.placeholders.published", "published"),
    DOCTOR_PLACEHOLDERS_ABSENT(
            "admin.doctor.placeholders.absent",
            "PlaceholderAPI is not on this server, so our placeholders show nothing; the rest works"),
    DOCTOR_SESSIONS_OPEN("admin.doctor.sessions.open", "<running> open"),
    DOCTOR_CONTESTS_NONE("admin.doctor.contests.none", "no contest was read, so there is nothing to enter"),
    DOCTOR_CONTESTS_READ("admin.doctor.contests.read", "<count> read"),
    DOCTOR_ENTRIES_LOADED("admin.doctor.entries.loaded", "<loaded> loaded"),
    DOCTOR_CONTEST_VOTES_LOADED("admin.doctor.contest-votes.loaded", "<loaded> loaded"),
    DOCTOR_CONTEST_RESULTS_LOADED("admin.doctor.contest-results.loaded", "<loaded> loaded"),
    DOCTOR_LEVELS_READ("admin.doctor.levels.read", "<highest> levels"),
    DOCTOR_REPORTS_MANY("admin.doctor.reports.many", "<open> waiting, that is a lot"),
    DOCTOR_REPORTS_WAITING("admin.doctor.reports.waiting", "<open> waiting"),
    DOCTOR_ESTATE_WORLDS_REACHABLE("admin.doctor.estate-worlds.reachable", "<known> reachable"),
    DOCTOR_NETWORK_ALONE("admin.doctor.network.alone", "this server is not on a network"),
    DOCTOR_NETWORK_UP("admin.doctor.network.up", "<named>, connected"),
    DOCTOR_NETWORK_DOWN("admin.doctor.network.down", "<named>, not connected, so the leaderboards here get old"),
    DOCTOR_DISCORD_COUNT("admin.doctor.discord.count", "<wired> of <how-many> events sent, <watched> contests watched"),
    DOCTOR_SLOTS_BOUGHT("admin.doctor.slots.bought", "<buyers> players bought one"),
    DOCTOR_CRASH_ITEMS_ON("admin.doctor.crash-items.on", "<on> of <how-many> rules on"),
    DOCTOR_TEMPLATES_SAVED("admin.doctor.templates.saved", "<kept> saved"),
    DOCTOR_MERGES_MERGED("admin.doctor.merges.merged", "<joined> merged plots"),
    DOCTOR_LETTINGS_COUNT("admin.doctor.lettings.count", "<offered> for rent, <tenancies> rented"),
    DOCTOR_MARKET_LISTED("admin.doctor.market.listed", "<listed> plots for sale"),
    DOCTOR_SHOP_COUNT("admin.doctor.shop.count", "<offered> offers, <owned> bought"),
    DOCTOR_SIGNS_NONE("admin.doctor.signs.none", "none set, so plots show no text"),
    DOCTOR_SIGNS_SHOWN("admin.doctor.signs.shown", "<lines> lines, <standing> shown"),
    DOCTOR_PERSONALITY_COUNT("admin.doctor.personality.count", "<offered> to choose from, <feeling> in use"),
    DOCTOR_CONTEST_BARS_SHOWN("admin.doctor.contest-bars.shown", "<showing> on screen"),
    DOCTOR_VIEWING_NONE("admin.doctor.viewing.none", "none set, so saved winners are not displayed in the world"),
    DOCTOR_VIEWING_UNUSABLE(
            "admin.doctor.viewing.unusable",
            "<wrote> set, none usable: they have owners, or their world is not a plot world"),
    DOCTOR_VIEWING_USABLE("admin.doctor.viewing.usable", "<free> of <wrote> usable"),
    DOCTOR_ARCHIVE_SAVED("admin.doctor.archive.saved", "<kept> builds saved"),
    DOCTOR_FOLLOWS_COUNT("admin.doctor.follows.count", "<held> follows, <watched> builders followed");
    public static final String DOCTOR_CHECKS = "admin.doctor.check";

    private final String path;
    private final String defaultTemplate;

    Keys(String path, String defaultTemplate) {
        this.path = path;
        this.defaultTemplate = defaultTemplate;
    }

    @Override
    public String path() {
        return path;
    }

    @Override
    public String defaultTemplate() {
        return defaultTemplate;
    }
}

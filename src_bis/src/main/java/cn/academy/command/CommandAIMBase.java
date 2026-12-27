package cn.academy.command;

import cn.academy.AcademyCraft;
import cn.academy.ability.Category;
import cn.academy.ability.CategoryManager;
import cn.academy.ability.Skill;
import cn.academy.datapart.AbilityData;
import cn.academy.datapart.CPData;
import cn.academy.datapart.CooldownData;
import cn.academy.util.ACCommand;
import cn.lambdalib2.datapart.PlayerDataTag;
import cn.lambdalib2.util.I18n;
import cn.lambdalib2.util.PlayerUtils;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;

/**
 * @author WeAthFolD
 */
public abstract class CommandAIMBase extends ACCommand {

    private static final String MSG_CLEAR_COOLDOWN = "clearcd";

    private static void sendChat(ServerCommandSource s, String key, Object ...pars) {
        PlayerUtils.sendChat(s, key, pars);
    }

    /** @RegCommand of the original (registered when the server starts). */
    public static void serverInit(CommandDispatcher<ServerCommandSource> dispatcher) {
        new CommandAIM().register(dispatcher);
        new CommandAIMP().register(dispatcher);
    }

    /**
     * This is the command used by the client, doesn't specify the player and works on the user.
     * This command will display a warning before you can use it.
     */
    public static class CommandAIM extends CommandAIMBase {

        static final String ID = "aim_cheats";

        public CommandAIM() {
            super("aim");
        }

        @Override
        public void execute(MinecraftServer svr, ServerCommandSource commandSender, String[] pars) {
            PlayerEntity player = commandSender.getPlayer();
            if (player == null) {
                AcademyCraft.log.warn("Attempt to use command \"aim\" in the console.");
                return;
            }

            if(!isActive(player) && svr.getSaveProperties().areCommandsAllowed()) {
                setActive(player, true);
            }

            for(int i=0;i<pars.length;i++){pars[i]=pars[i].toLowerCase();}
            if(pars.length == 1) {
                switch(pars[0]) {
                    case "cheats_on":
                        setActive(player, true);
                        sendChat(commandSender, locSuccessful());
                        sendChat(commandSender, getLoc("warning"));
                        return;
                    case "cheats_off":
                        setActive(player, false);
                        sendChat(commandSender, locSuccessful());
                        return;
                    case "?":
                    case "help":
                        for(String c : commands)
                        {
                            sendChat(commandSender, getLoc(c));
                        }
                        return;
                }

            }

            if(!isActive(player) && !player.getAbilities().creativeMode) {
                sendChat(commandSender, getLoc("notactive"));
                return;
            }

            if(pars.length == 0) {
                sendChat(commandSender, getLoc("help"));
                return;
            }

            matchCommands(commandSender, player, pars);
        }

        private void setActive(PlayerEntity player, boolean data) {
            PlayerDataTag.get(player).getTag().putBoolean(ID, data);
        }

        private boolean isActive(PlayerEntity player) {
            return PlayerDataTag.get(player).getTag().getBoolean(ID);
        }

    }

    /**
     * This is the command for the OPs and server console. You must specify the player name.
     */
    public static class CommandAIMP extends CommandAIMBase {

        public CommandAIMP() {
            super("aimp");
        }

        @Override
        public void execute(MinecraftServer svr, ServerCommandSource ics, String[] pars) {
            for(int i=0;i<pars.length;i++){pars[i]=pars[i].toLowerCase();}
            if(pars.length == 0) {
                sendChat(ics, getLoc("help"));
                return;
            }

            //Try to locate the player.
            PlayerEntity player = null;

            //Using player parameter
            player = svr.getPlayerManager().getPlayer(pars[0]);

            if(player != null) {
                String[] newPars = new String[pars.length - 1];
                for(int i = 0; i < newPars.length; ++i) {
                    newPars[i] = pars[i + 1];
                }

                matchCommands(ics, player, newPars);
            } else if (pars[0].equals("catlist")) {
                sendChat(ics, getLoc("cats"));
                List<Category> catList = CategoryManager.INSTANCE.getCategories();
                for(int i = 0; i < catList.size(); ++i) {
                    Category cat = catList.get(i);
                    sendChat(ics, "#" + i + " " + cat.getName() + ": " + cat.getDisplayName());
                }
            } else if (pars[0].equals("help") || pars[0].equals("?")) {
                for(String c : commands) {
                    sendChat(ics, getLoc(c));
                }
            }else{
                sendChat(ics, locNoPlayer());
            }
        }

    }

    String[] commands = {
        "help", "cat", "catlist",
        "learn", "learn_all", "reset",
        "learned", "skills", "fullcp",
        "level", "exp", "cd_clear", "maxout",
        "vat", "fill", "guards", "plans"
    };

    public CommandAIMBase(String name) {
        super(name);
    }

    protected void matchCommands(ServerCommandSource ics, PlayerEntity player, String[] pars) {
        AbilityData aData = AbilityData.get(player);
        switch(pars[0]) {

        case "cat": {
            if(pars.length == 1) {
                sendChat(ics, getLoc("curcat"), aData.hasCategory() ?
                        aData.getCategory().getDisplayName() :
                        I18n.translateToLocal(getLoc("nonecat")));
                return;
            } else if(pars.length == 2) {
                String catName = pars[1];
                Category cat = CategoryManager.INSTANCE.getCategory(catName);
                if(cat != null) {
                    aData.setCategory(cat);
                    sendChat(ics, locSuccessful());
                } else {
                    sendChat(ics, getLoc("nocat"));
                }
                return;
            }
            break;
        }

        case "catlist": {
            sendChat(ics, getLoc("cats"));
            List<Category> catList = CategoryManager.INSTANCE.getCategories();
            for(int i = 0; i < catList.size(); ++i) {
                Category cat = catList.get(i);
                sendChat(ics, "#" + i + " " + cat.getName() + ": " + cat.getDisplayName());
            }
            break;
        }

        case "learn": {
            if (aData.hasCategory()) {
                Skill s = tryParseSkill(aData.getCategory(), pars[1]);
                if(s == null) {
                    sendChat(ics, getLoc("noskill"));
                } else {
                    aData.learnSkill(s);
                }
            } else {
                sendChat(ics, getLoc("nonecathint"));
            }
            return;
        }

        case "unlearn": {
            if (aData.hasCategory()) {
                Category cat = aData.getCategory();
                Skill s = tryParseSkill(cat, pars[1]);
                if(s == null) {
                    sendChat(ics, getLoc("noskill"));
                } else {
                    aData.setSkillLearnState(s, false);
                }
            } else {
                sendChat(ics, getLoc("nonecathint"));
            }
            return;
        }

        case "learn_all": {
            if (aData.hasCategory()) {
                aData.learnAllSkills();
                sendChat(ics, locSuccessful());
            } else {
                sendChat(ics, getLoc("nonecathint"));
            }
            return;
        }

        case "reset": {
            aData.setCategory(null);
            sendChat(ics, locSuccessful());
            return;
        }

        case "learned": {
            StringBuilder sb = new StringBuilder();

            boolean begin = true;
            for(Skill s : aData.getLearnedSkillList()) {
                sb.append(begin ? "" : ", ").append(s.getName());
                begin = false;
            }

            sendChat(ics, getLoc("learned.format"), sb.toString());
            return;
        }

        case "skills": {
            if (aData.hasCategory()) {
                Category cat = aData.getCategory();
                for(Skill s : cat.getSkillList()) {
                    sendChat(ics, "#" + s.getID() + " " + s.getName() + ": " + s.getDisplayName());
                }
            } else {
                sendChat(ics, getLoc("nonecathint"));
            }
            return;
        }

        case "level": {

            if(pars.length == 1) {
                sendChat(ics, "" + aData.getLevel());
            } else {
                try
                {
                    int lv = Integer.valueOf(pars[1]);
                    if(lv > 0 && lv <= 5) {
                        aData.setLevel(lv);
                        sendChat(ics, locSuccessful());
                    } else {
                        sendChat(ics, this.getLoc("outofrange"), 1, 5);
                    }
                }
                catch(NumberFormatException e)
                {
                    sendChat(ics, this.getLoc("invalidnum"), pars[1]);
                }

            }

            return;
        }

        case "fullcp": {

            if (aData.hasCategory()) {
                CPData cpData = CPData.get(player);
                cpData.setCP(cpData.getMaxCP());
                cpData.setOverload(0);
                sendChat(ics, locSuccessful());
                return;
            } else {
                sendChat(ics, getLoc("nonecathint"));
            }
            return;
        }

        case "exp": {

            if (aData.hasCategory()) {
                Category cat = aData.getCategory();

                if (pars.length == 1) {
                    sendChat(ics, this.locInvalid());
                } else {
                    Skill skill = tryParseSkill(cat, pars[1]);
                    if(skill == null) {
                        sendChat(ics, getLoc("noskill"));
                    } else {
                        if(pars.length == 2) {
                            sendChat(ics, this.getLoc("curexp"), skill.getDisplayName(), aData.getSkillExp(skill) * 100);
                        } else if(pars.length == 3) {
                            Float exp = tryParseFloat(pars[2]);
                            if(exp < 0 || exp > 1) {
                                sendChat(ics, this.getLoc("outofrange"), 0.0f, 1.0f);
                            } else {
                                aData.setSkillExp(skill, exp);
                                sendChat(ics, this.locSuccessful());
                            }
                        } else {
                            sendChat(ics, this.locInvalid());
                        }
                    }
                }
            } else {
                sendChat(ics, getLoc("nonecathint"));
            }
            return;
        }

        case "cd_clear": {

            if (aData.hasCategory()) {
                CooldownData.of(player).clear();
                sendChat(ics, locSuccessful());
                return;
            } else {
                sendChat(ics, getLoc("nonecathint"));
            }
            return;
        }

        case "maxout": {

            if (aData.hasCategory()) {
                aData.maxOutLevelProgress();
                sendChat(ics, locSuccessful());
                return;
            } else {
                sendChat(ics, getLoc("nonecathint"));
            }
            return;
        }

        // Mental Out (not part of the original mod): to test the player's Exterior Vat
        case "vat": {
            cn.academy.ability.vanilla.mentalout.vat.TileExteriorVat vat = player instanceof ServerPlayerEntity sp ?
                    cn.academy.ability.vanilla.mentalout.MentalOutHelper.linkedVat(sp) : null;
            if (vat == null) {
                sendChat(ics, getLoc("novat"));
                return;
            }
            if (pars.length >= 2) {
                switch (pars[1]) {
                    case "develop" -> vat.development = 1;
                    case "fill" -> vat.energy = vat.getMaxEnergy();
                    case "reset" -> {
                        vat.development = 0;
                        vat.energy = 0;
                    }
                    default -> {
                        sendChat(ics, locInvalid());
                        return;
                    }
                }
                vat.markDirty();
                vat.sync();
            }
            sendChat(ics, getLoc("vatstate"), vat.getPos().toShortString(),
                    String.format("%.1f", vat.development * 100), (int) vat.energy, (int) vat.getMaxEnergy());
            return;
        }

        // Mental Out (not part of the original mod): the player's guards of Queen's Guard, and forgetting them all
        case "guards": {
            if (!(player instanceof ServerPlayerEntity sp)) {
                return;
            }
            java.util.Set<java.util.UUID> guards = cn.academy.ability.vanilla.mentalout.MentalOutData.get(sp).guards();
            if (pars.length >= 2) {
                if (!pars[1].equals("reset")) {
                    sendChat(ics, locInvalid());
                    return;
                }
                int listed = guards.size();
                int released = cn.academy.ability.vanilla.mentalout.ai.MindControl.releaseAllGuards(sp);
                cn.academy.ability.vanilla.mentalout.MentalOutData.get(sp).pruneSpots();
                sendChat(ics, getLoc("guardsreset"), listed, released);
                return;
            }
            sendChat(ics, getLoc("guardsstate"), guards.size());
            for (java.util.UUID id : guards) {
                net.minecraft.entity.Entity e = sp.getServer() == null ? null : findLoaded(sp.getServer(), id);
                if (e != null) {
                    sendChat(ics, getLoc("guardsloaded"), e.getDisplayName(), e.getBlockPos().toShortString(),
                            e.getWorld().getRegistryKey().getValue().toString());
                } else {
                    cn.academy.ability.vanilla.mentalout.MentalOutData.Spot spot =
                            cn.academy.ability.vanilla.mentalout.MentalOutData.get(sp).spot(id);
                    net.minecraft.util.math.ChunkPos cp = spot == null ? null : new net.minecraft.util.math.ChunkPos(spot.chunk());
                    sendChat(ics, getLoc("guardsfar"), cp == null ? "?" : (cp.getCenterX() + " " + cp.getCenterZ()),
                            spot == null ? "?" : spot.world().toString());
                }
            }
            return;
        }

        // Precision Assembly Unit (not part of the original mod): the plans the player knows; all of them, none
        case "plans": {
            cn.academy.assembly.AssemblyData plans = cn.academy.assembly.AssemblyData.get(player);
            List<net.minecraft.util.Identifier> all = cn.academy.assembly.AssemblyRecipe.all(player.getWorld()).stream()
                    .filter(cn.academy.assembly.AssemblyRecipe::needsPlan).map(cn.academy.assembly.AssemblyRecipe::object).toList();
            if (pars.length >= 2) {
                switch (pars[1]) {
                    case "all" -> plans.learn(all);
                    case "none" -> plans.forget();
                    default -> {
                        sendChat(ics, locInvalid());
                        return;
                    }
                }
            }
            sendChat(ics, getLoc("plansstate"), (int) all.stream().filter(plans::knows).count(), all.size());
            return;
        }

        // Not part of the original mod: fills the energy of the machine the player looks at (to test the Exterior
        // vat, the matter fabricator...): a tile receiving wireless energy, the origin of a multiblock
        case "fill": {
            net.minecraft.util.hit.HitResult hit = player.raycast(10, 1, false);
            net.minecraft.block.entity.BlockEntity te = null;
            if (hit instanceof net.minecraft.util.hit.BlockHitResult bhit &&
                    hit.getType() == net.minecraft.util.hit.HitResult.Type.BLOCK) {
                net.minecraft.util.math.BlockPos pos = bhit.getBlockPos();
                net.minecraft.world.World world = player.getWorld();
                if (world.getBlockState(pos).getBlock() instanceof cn.lambdalib2.multiblock.BlockMulti multi &&
                        multi.getOrigin(world, pos) != null) {
                    pos = multi.getOrigin(world, pos);
                }
                te = world.getBlockEntity(pos);
            }
            if (!(te instanceof cn.academy.block.tileentity.TileReceiverBase receiver)) {
                sendChat(ics, getLoc("nofill"));
                return;
            }
            receiver.energy = receiver.getMaxEnergy();
            receiver.markDirty();
            if (receiver instanceof cn.academy.ability.vanilla.mentalout.vat.TileExteriorVat vat) {
                vat.sync();
            } else if (receiver instanceof cn.academy.ability.vanilla.darkmatter.machine.TileMatterFabricator fab) {
                fab.sync();
            } else if (receiver instanceof cn.academy.assembly.unit.TileAssemblyUnit unit) {
                unit.sync();
            }
            sendChat(ics, getLoc("filled"), (int) receiver.getMaxEnergy());
            return;
        }

        default: {
            sendChat(ics, getLoc("nocomm"));
            return;
        }
        }
    }

    /** A loaded entity of any world by its id. */
    private static net.minecraft.entity.Entity findLoaded(net.minecraft.server.MinecraftServer server, java.util.UUID id) {
        for (net.minecraft.server.world.ServerWorld w : server.getWorlds()) {
            net.minecraft.entity.Entity e = w.getEntity(id);
            if (e != null) {
                return e;
            }
        }
        return null;
    }

    private Integer tryParseInt(String str) {
        try {
            return Integer.parseInt(str);
        } catch(NumberFormatException e) {
            return null;
        }
    }

    private Float tryParseFloat(String str) {
        try {
            return Float.parseFloat(str);
        } catch(NumberFormatException e) {
            return null;
        }
    }

    private Skill tryParseSkill(Category cat, String str) {
        if(cat == null)
            return null;
        Integer i = tryParseInt(str);
        if(i != null)
            return cat.getSkill(i);
        return cat.getSkill(str);
    }

}

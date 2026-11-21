"""
Mechanical first-pass conversion of original AcademyCraft (Forge 1.12.2, MCP names) Java sources
to the Fabric 1.21.1 port (Yarn names + cn.lambdalib2 compat layer).

Usage (from src_bis):
    python -I tools/port112.py [--force] [--ll2] <path relative to ../src/main/java (or LambdaLib2-ref/src/main/java with --ll2)> ...

The output always needs a manual review / compile pass: this only does the repetitive renames.
Existing target files are never overwritten unless --force is given.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ORIG = os.path.join(os.path.dirname(ROOT), "src", "main", "java")
LL2 = os.path.join(os.path.dirname(os.path.dirname(ROOT)), "LambdaLib2-ref", "src", "main", "java")
DEST = os.path.join(ROOT, "src", "main", "java")

IMPORT_MAP = {
    "net.minecraftforge.fml.common.eventhandler.Event": "cn.lambdalib2.event.Event",
    "net.minecraftforge.fml.common.eventhandler.Cancelable": "cn.lambdalib2.event.Cancelable",
    "net.minecraftforge.fml.common.eventhandler.SubscribeEvent": "cn.lambdalib2.event.SubscribeEvent",
    "net.minecraftforge.fml.common.eventhandler.EventPriority": "cn.lambdalib2.event.EventPriority",
    "net.minecraftforge.common.MinecraftForge": "cn.lambdalib2.event.MinecraftForge",
    "net.minecraftforge.fml.relauncher.Side": "cn.lambdalib2.util.Side",
    "net.minecraft.entity.player.EntityPlayer": "net.minecraft.entity.player.PlayerEntity",
    "net.minecraft.entity.player.EntityPlayerMP": "net.minecraft.server.network.ServerPlayerEntity",
    "net.minecraft.entity.EntityLivingBase": "net.minecraft.entity.LivingEntity",
    "net.minecraft.util.ResourceLocation": "net.minecraft.util.Identifier",
    "net.minecraft.nbt.NBTTagCompound": "net.minecraft.nbt.NbtCompound",
    "net.minecraft.nbt.NBTTagList": "net.minecraft.nbt.NbtList",
    "net.minecraft.nbt.NBTBase": "net.minecraft.nbt.NbtElement",
    "net.minecraft.nbt.NBTTagString": "net.minecraft.nbt.NbtString",
    "net.minecraft.nbt.NBTTagByteArray": "net.minecraft.nbt.NbtByteArray",
    "net.minecraft.nbt.NBTTagIntArray": "net.minecraft.nbt.NbtIntArray",
    "net.minecraft.util.math.AxisAlignedBB": "net.minecraft.util.math.Box",
    "net.minecraft.util.EnumFacing": "net.minecraft.util.math.Direction",
    "net.minecraft.util.math.RayTraceResult": "cn.lambdalib2.util.RayTraceResult",
    "net.minecraft.client.Minecraft": "net.minecraft.client.MinecraftClient",
    "net.minecraft.util.text.translation.I18n": "cn.lambdalib2.util.I18n",
    "net.minecraft.client.resources.I18n": "cn.lambdalib2.util.I18n",
    "org.lwjgl.opengl.GL11": "cn.lambdalib2.render.legacy.GL11",
    "org.lwjgl.util.Color": "cn.lambdalib2.util.Color",
    "net.minecraftforge.fml.common.gameevent.TickEvent": "cn.lambdalib2.event.forge.TickEvent",
    "net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent": "cn.lambdalib2.event.forge.TickEvent.ClientTickEvent",
    "net.minecraftforge.fml.common.gameevent.TickEvent.ServerTickEvent": "cn.lambdalib2.event.forge.TickEvent.ServerTickEvent",
    "net.minecraftforge.fml.common.gameevent.TickEvent.PlayerTickEvent": "cn.lambdalib2.event.forge.TickEvent.PlayerTickEvent",
    "net.minecraftforge.fml.common.gameevent.TickEvent.Phase": "cn.lambdalib2.event.forge.TickEvent.Phase",
    "net.minecraftforge.fml.common.gameevent.PlayerEvent": "cn.lambdalib2.event.forge.PlayerEvent",
    "net.minecraftforge.event.entity.player.PlayerEvent": "cn.lambdalib2.event.forge.PlayerEvent",
    "net.minecraftforge.event.entity.living.LivingHurtEvent": "cn.lambdalib2.event.forge.LivingHurtEvent",
    "net.minecraftforge.event.entity.living.LivingAttackEvent": "cn.lambdalib2.event.forge.LivingAttackEvent",
    "net.minecraftforge.event.entity.living.LivingDeathEvent": "cn.lambdalib2.event.forge.LivingDeathEvent",
    "net.minecraftforge.event.entity.living.LivingEvent": "cn.lambdalib2.event.forge.LivingEvent",
    "net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent": "cn.lambdalib2.event.forge.LivingEvent.LivingUpdateEvent",
    "net.minecraftforge.event.entity.player.PlayerWakeUpEvent": "cn.lambdalib2.event.forge.PlayerWakeUpEvent",
    "net.minecraftforge.fml.common.network.FMLNetworkEvent.ClientDisconnectionFromServerEvent": "cn.lambdalib2.event.forge.ClientDisconnectionFromServerEvent",
    "net.minecraft.util.text.TextComponentTranslation": "net.minecraft.text.Text",
    "net.minecraft.util.text.TextComponentString": "net.minecraft.text.Text",
    "net.minecraft.util.text.ITextComponent": "net.minecraft.text.Text",
    "net.minecraft.tileentity.TileEntity": "net.minecraft.block.entity.BlockEntity",
    "net.minecraftforge.common.config.Configuration": "cn.lambdalib2.config.Configuration",
    "net.minecraftforge.common.config.Property": "cn.lambdalib2.config.Property",
    "net.minecraft.client.gui.ScaledResolution": "cn.lambdalib2.util.ScaledResolution",
    "org.lwjgl.util.vector.Vector2f": "org.joml.Vector2f",
    "org.lwjgl.util.vector.Vector3f": "org.joml.Vector3f",
    "net.minecraft.client.renderer.GlStateManager": "cn.lambdalib2.render.legacy.GlStateManager",
    "org.lwjgl.opengl.GL13": "cn.lambdalib2.render.legacy.GL13",
    "org.lwjgl.opengl.GL20": "cn.lambdalib2.render.legacy.GL20",
    "net.minecraft.util.SoundCategory": "net.minecraft.sound.SoundCategory",
    "net.minecraft.util.SoundEvent": "net.minecraft.sound.SoundEvent",
    "net.minecraft.util.math.MathHelper": "net.minecraft.util.math.MathHelper",
    "net.minecraft.init.Blocks": "net.minecraft.block.Blocks",
    "net.minecraft.init.Items": "net.minecraft.item.Items",
    "net.minecraft.block.state.IBlockState": "net.minecraft.block.BlockState",
    "net.minecraft.item.ItemBlock": "net.minecraft.item.BlockItem",
    "net.minecraft.util.EnumHand": "net.minecraft.util.Hand",
    "net.minecraft.util.EnumActionResult": "net.minecraft.util.ActionResult",
    "net.minecraft.inventory.Container": "net.minecraft.screen.ScreenHandler",
    "net.minecraft.inventory.Slot": "net.minecraft.screen.slot.Slot",
    "net.minecraft.inventory.IInventory": "net.minecraft.inventory.Inventory",
    "net.minecraft.entity.player.InventoryPlayer": "net.minecraft.entity.player.PlayerInventory",
    "net.minecraft.world.WorldServer": "net.minecraft.server.world.ServerWorld",
    "net.minecraft.client.multiplayer.WorldClient": "net.minecraft.client.world.ClientWorld",
    "net.minecraft.potion.PotionEffect": "net.minecraft.entity.effect.StatusEffectInstance",
    "net.minecraft.init.MobEffects": "net.minecraft.entity.effect.StatusEffects",
    "net.minecraft.entity.item.EntityItem": "net.minecraft.entity.ItemEntity",
    "net.minecraft.world.IBlockAccess": "net.minecraft.world.BlockView",
    "net.minecraft.client.entity.EntityPlayerSP": "net.minecraft.client.network.ClientPlayerEntity",
    "net.minecraft.entity.EntityLiving": "net.minecraft.entity.mob.MobEntity",
    "net.minecraft.util.math.Vec3i": "net.minecraft.util.math.Vec3i",
    "net.minecraft.client.renderer.entity.RenderManager": "net.minecraft.client.render.entity.EntityRenderDispatcher",
    "org.lwjgl.opengl.GL12": "cn.lambdalib2.render.legacy.GL11",

}

DELETE_IMPORTS = [
    "net.minecraftforge.fml.relauncher.SideOnly",
    "cn.lambdalib2.registry.StateEventCallback",
    "cn.lambdalib2.registry.mc.RegEventHandler",
    "net.minecraftforge.fml.common.event.",
]

STATIC_IMPORT_MAP = {
    "org.lwjgl.opengl.GL11": "cn.lambdalib2.render.legacy.GL11",
    "org.lwjgl.opengl.GL12": "cn.lambdalib2.render.legacy.GL11",
    "org.lwjgl.opengl.GL13": "cn.lambdalib2.render.legacy.GL13",
    "org.lwjgl.opengl.GL20": "cn.lambdalib2.render.legacy.GL20",
}

CODE_SUBS = [
    (r"@SideOnly\(Side\.(CLIENT|SERVER)\)\s*\n", ""),
    (r"@SideOnly\(Side\.(CLIENT|SERVER)\)\s*", ""),
    (r"@StateEventCallback(\([^)]*\))?", r"/* @StateEventCallback\1 */"),
    (r"@RegEventHandler(\([^)]*\))?", r"/* @RegEventHandler\1 */"),
    (r"(\w+)\(\s*FML\w+Event\s+\w+\s*\)", r"\1()"),
    (r"\bEntityPlayerMP\b", "ServerPlayerEntity"),
    (r"\bEntityPlayer\b", "PlayerEntity"),
    (r"\bEntityLivingBase\b", "LivingEntity"),
    (r"\bnew ResourceLocation\(", "Identifier.of("),
    (r"\bResourceLocation\b", "Identifier"),
    (r"\bNBTTagCompound\b", "NbtCompound"),
    (r"\bNBTTagList\b", "NbtList"),
    (r"\bNBTTagString\b", "NbtString"),
    (r"\bNBTTagByteArray\b", "NbtByteArray"),
    (r"\bNBTTagIntArray\b", "NbtIntArray"),
    (r"\bNBTBase\b", "NbtElement"),
    (r"\bAxisAlignedBB\b", "Box"),
    (r"\bEnumFacing\b", "Direction"),
    (r"\bTileEntity\b", "BlockEntity"),
    (r"Minecraft\.getMinecraft\(\)", "MinecraftClient.getInstance()"),
    (r"\bMinecraft\b(?!Client|Forge)", "MinecraftClient"),
    (r"new TextComponentTranslation\(", "Text.translatable("),
    (r"new TextComponentString\(", "Text.literal("),
    (r"\bITextComponent\b", "Text"),
    # NBT
    (r"\.setInteger\(", ".putInt("),
    (r"\.getInteger\(", ".getInt("),
    (r"\.setFloat\(", ".putFloat("),
    (r"\.setDouble\(", ".putDouble("),
    (r"\.setBoolean\(", ".putBoolean("),
    (r"\.setString\(", ".putString("),
    (r"\.setByte\(", ".putByte("),
    (r"\.setShort\(", ".putShort("),
    (r"\.setLong\(", ".putLong("),
    (r"\.setIntArray\(", ".putIntArray("),
    (r"\.setByteArray\(", ".putByteArray("),
    (r"\.setTag\(", ".put("),
    (r"\.getCompoundTag\(", ".getCompound("),
    (r"\.getTagList\(", ".getList("),
    (r"\.hasKey\(", ".contains("),
    (r"\.removeTag\(", ".remove("),
    (r"\.tagCount\(\)", ".size()"),
    (r"\.appendTag\(", ".add("),
    (r"\.getCompoundTagAt\(", ".getCompound("),
    # Entity / world
    (r"\.isRemote\b", ".isClient"),
    (r"\b(player|entity|ent|target|living|thrower|owner|e|p|getPlayer\(\)|getEntity\(\)|ctx\.player|this)\.world\b", r"\1.getWorld()"),
    (r"\.getEntityWorld\(\)", ".getWorld()"),
    (r"\.posX\b", ".getX()"),
    (r"\.posY\b", ".getY()"),
    (r"\.posZ\b", ".getZ()"),
    (r"\.isDead\(\)", ".isRemoved()"),
    (r"\.isDead\b", ".isRemoved()"),
    (r"\.setDead\(\)", ".discard()"),
    (r"\.getEntityId\(\)", ".getId()"),
    (r"\.prevRotationYaw\b", ".prevYaw"),
    (r"\.prevRotationPitch\b", ".prevPitch"),
    (r"\.rotationYawHead\b", ".getHeadYaw()"),
    (r"\.getRotationYawHead\(\)", ".getHeadYaw()"),
    (r"\.rotationYaw\b", ".getYaw()"),
    (r"\.rotationPitch\b", ".getPitch()"),
    (r"\.getHeldItemMainhand\(\)", ".getMainHandStack()"),
    (r"\.getHeldItemOffhand\(\)", ".getOffHandStack()"),
    (r"\.capabilities\.isCreativeMode", ".getAbilities().creativeMode"),
    (r"\.getDistanceSq\(", ".squaredDistanceTo("),
    (r"\.getDistance\(", ".distanceTo("),
    (r"\.getPositionEyes\(", ".getCameraPosVec("),
    (r"\.getLookVec\(\)", ".getRotationVector()"),
    (r"\.getPositionVector\(\)", ".getPos()"),
    (r"\.getEntityBoundingBox\(\)", ".getBoundingBox()"),
    (r"\.attackEntityFrom\(", ".damage("),
    (r"\.getTileEntity\(", ".getBlockEntity("),
    (r"\.squareDistanceTo\(", ".squaredDistanceTo("),
    (r"\.lengthVector\(\)", ".length()"),
    (r"\.rotateYaw\(", ".rotateY("),
    (r"\.rotatePitch\(", ".rotateX("),
    (r"\.getEyeHeight\(\)", ".getStandingEyeHeight()"),
    (r"\bGameRegistry\.", "/*TODO(port) GameRegistry*/ GameRegistry."),
]


def convert(text):
    out_lines = []
    for line in text.split("\n"):
        m = re.match(r"^import\s+static\s+([\w.]+)\.\*;\s*$", line)
        if m and m.group(1) in STATIC_IMPORT_MAP:
            out_lines.append("import static " + STATIC_IMPORT_MAP[m.group(1)] + ".*;")
            continue
        m = re.match(r"^import\s+static\s+org\.lwjgl\.opengl\.GL(11|12|13|20)\.(\w+);\s*$", line)
        if m:
            target = "GL11" if m.group(1) in ("11", "12") else "GL" + m.group(1)
            out_lines.append("import static cn.lambdalib2.render.legacy." + target + "." + m.group(2) + ";")
            continue
        m = re.match(r"^import\s+([\w.]+);\s*$", line)
        if m:
            name = m.group(1)
            if any(name == d or (d.endswith(".") and name.startswith(d)) for d in DELETE_IMPORTS):
                continue
            if name in IMPORT_MAP:
                out_lines.append("import " + IMPORT_MAP[name] + ";")
                continue
        out_lines.append(line)
    text = "\n".join(out_lines)
    for pat, rep in CODE_SUBS:
        text = re.sub(pat, rep, text)
    # Deduplicate imports
    seen = set()
    final = []
    for line in text.split("\n"):
        if line.startswith("import "):
            if line in seen:
                continue
            seen.add(line)
        final.append(line)
    return "\n".join(final)


def main(argv):
    force = False
    root = ORIG
    paths = []
    for a in argv:
        if a == "--force":
            force = True
        elif a == "--ll2":
            root = LL2
        else:
            paths.append(a)
    for rel in paths:
        src = os.path.join(root, rel)
        dst = os.path.join(DEST, rel)
        if not os.path.isfile(src):
            print("MISSING", rel)
            continue
        if os.path.exists(dst) and not force:
            print("SKIP (exists)", rel)
            continue
        with open(src, "r", encoding="utf-8") as f:
            text = f.read()
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        with open(dst, "w", encoding="utf-8", newline="\n") as f:
            f.write(convert(text))
        print("OK", rel)


if __name__ == "__main__":
    main(sys.argv[1:])

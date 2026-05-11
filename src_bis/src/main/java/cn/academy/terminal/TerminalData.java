package cn.academy.terminal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Port of TerminalData from LambdaLib2 DataPart to Fabric AttachmentType.
 */
public class TerminalData {

    public static final Codec<TerminalData> CODEC = net.minecraft.nbt.NbtCompound.CODEC.xmap(TerminalData::fromNbt, TerminalData::toNbt);

    private List<Integer> installedNameHashes = new ArrayList<>();
    private boolean isInstalled = false;

    public TerminalData() {}

    public static TerminalData get(PlayerEntity player) {
        return player.getAttachedOrCreate(cn.academy.datapart.ACDataAttachments.TERMINAL_DATA);
    }

    public List<App> getInstalledApps() {
        return AppRegistry.enumeration().stream().filter(this::isInstalled).collect(Collectors.toList());
    }

    public boolean isInstalled(App app) {
        return app.isPreInstalled() || installedNameHashes.contains(app.getName().hashCode());
    }

    public boolean isTerminalInstalled() {
        return isInstalled;
    }

    /**
     * Server only. Installs the data terminal.
     */
    public void install(PlayerEntity player) {
        if (!isInstalled) {
            isInstalled = true;
            // TODO: sync and inform
        }
    }

    /**
     * Server only. Installs the given app.
     */
    public void installApp(PlayerEntity player, App app) {
        if (!isInstalled(app)) {
            installedNameHashes.add(app.getName().hashCode());
            // TODO: sync and inform
        }
    }

    public NbtCompound toNbt() {
        NbtCompound tag = new NbtCompound();
        tag.putBoolean("isInstalled", isInstalled);
        int[] hashes = new int[installedNameHashes.size()];
        for (int i = 0; i < hashes.length; i++) hashes[i] = installedNameHashes.get(i);
        tag.putIntArray("installedHashes", hashes);
        return tag;
    }

    public static TerminalData fromNbt(NbtCompound tag) {
        TerminalData data = new TerminalData();
        data.isInstalled = tag.getBoolean("isInstalled");
        int[] hashes = tag.getIntArray("installedHashes");
        data.installedNameHashes = new ArrayList<>();
        for (int h : hashes) data.installedNameHashes.add(h);
        return data;
    }
}

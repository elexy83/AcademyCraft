package cn.academy.misc.media;

import cn.academy.AcademyCraft;
import cn.academy.Resources;
import cn.lambdalib2.util.I18n;
import cn.lambdalib2.util.ResourceUtils;
import cn.lambdalib2.util.SideUtils;
import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Identifier;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * object MediaManagerInit of MediaManager.scala.
 * <p>
 * 1.21: the cover textures of the external medias are set once the client has started (there's no texture manager at
 * init), by {@link MediaManagerClient#loadCovers()}; the length of an ogg file is read with stb_vorbis (1.12: JOrbis).
 */
public final class MediaManagerInit {

    static final Identifier missingCover = Resources.getTexture("guis/icons/icon_nomedia");

    /** The external medias and their cover file, whose texture is set when the client has started. */
    static final List<Media> externalMedias = new ArrayList<>();
    static final List<File> externalCoverFiles = new ArrayList<>();

    private MediaManagerInit() {}

    /** @StateEventCallback init(FMLInitializationEvent) */
    public static void init() {
        if (SideUtils.isClientEnvironment()) {
            loadClient();
        } else {
            loadServer();
        }
    }

    /* @SideOnly(Side.CLIENT) */
    static void loadClient() {
        Config conf = readDefaultConfig();

        File path = checkPath(rootFolder());

        // Copy the readme_template.txt to the folder.
        {
            Path dest = new File(path, "README.txt").toPath();
            try {
                Files.copy(ResourceUtils.getResourceStream(
                        Resources.res("media/readme_template.txt")),
                        dest, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                AcademyCraft.log.error("Can't copy media readme file.");
            }
        }

        // Parse default medias.
        for (String id : conf.getStringList("default_medias")) {
            try {
                Path dst = new File(path, id + ".ogg").toPath();
                Files.copy(ResourceUtils.getResourceStream(
                        Resources.res("media/source/" + id + ".ogg")),
                        dst, StandardCopyOption.REPLACE_EXISTING);

                MediaManager.register(newInternal(id, dst.toUri().toURL()));
            } catch (IOException e) {
                AcademyCraft.log.error("Can't copy media file " + id + ".");
            }
        }

        // Parse external medias.
        File coverPath = checkPath(new File(path, "cover"));
        File sourcePath = checkPath(new File(path, "source"));

        for (File sound : sourcePath.listFiles()) {
            if (!sound.getName().endsWith(".ogg")) {
                continue;
            }
            String name = sound.getName();
            int dot = name.indexOf('.');
            String id = dot == -1 ? name : name.substring(0, dot);

            Media media = newExternal(id, toURL(sound));
            if (media != null) {
                // Manually override the texture (1.21: when the client has started)
                externalMedias.add(media);
                externalCoverFiles.add(new File(coverPath, id + ".png"));

                MediaManager.register(media);
            }
        }
    }

    static void loadServer() {
        Config conf = readDefaultConfig();
        for (String id : conf.getStringList("default_medias")) {
            MediaManager.register(newInternal(id, null));
        }
    }

    static File checkPath(File file) {
        if (!file.exists()) {
            if (!file.mkdirs()) {
                throw new IllegalArgumentException("requirement failed");
            }
        }
        return file;
    }

    /** @return the length in seconds, null if the file can't be read (Option[Float]) */
    static Float calculateLength(URL url) {
        if (url == null) {
            return 0f;
        }
        try {
            return MediaManagerClient.oggLength(url);
        } catch (Exception e) {
            return null;
        }
    }

    static Media newExternal(String id, URL url) {
        Float length = calculateLength(url);
        if (length == null) {
            return null;
        }
        return new Media(true, id, url, length) {
            @Override
            public String name() {
                return propExternalName().getString();
            }

            @Override
            public String desc() {
                return propExternalDesc().getString();
            }
        };
    }

    static Media newInternal(String id, URL url) {
        Float length = calculateLength(url);
        if (length == null) {
            throw new NoSuchElementException("None.get");
        }
        return new Media(false, id, url, length) {
            @Override
            public String name() {
                return I18n.translateToLocal("ac.media." + id + ".name");
            }

            @Override
            public String desc() {
                return I18n.translateToLocal("ac.media." + id + ".desc");
            }
        };
    }

    /** _rootFolder_c of the original: the acmedia folder of the game directory (client only) */
    static File rootFolder() {
        return FabricLoader.getInstance().getGameDir().resolve("acmedia").toFile();
    }

    static Config readDefaultConfig() {
        InputStreamReader rdr = new InputStreamReader(ResourceUtils.getResourceStream(Resources.res("media/default.conf")));
        return ConfigFactory.parseReader(rdr);
    }

    private static URL toURL(File file) {
        try {
            return file.toURI().toURL();
        } catch (MalformedURLException e) {
            throw new RuntimeException(e);
        }
    }

}

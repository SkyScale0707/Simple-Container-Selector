package com.ggscale.containers;

import java.nio.file.Path;

import org.jetbrains.annotations.Nullable;

import com.ggscale.SimpleContainerSelector;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.WorldSavePath;
import net.minecraft.world.World;

/**
 * 当前容器的存档目录解析与绑定。
 *
 * <p>
 * 容器状态文件位于当前存档下的
 * {@code <save>/simple-container-selector/containertags.json} 与
 * {@code <save>/simple-container-selector/containerentitytags.json}。
 * 本类只负责确定当前存档目录、监听世界加载以及在存档切换时通知
 * {@link ContainerTags}；JSON 读写仍由 {@link ContainerTags} 完成。
 * </p>
 */
public final class SaveDirectory {
    private static final String DIRECTORY_NAME = SimpleContainerSelector.MOD_ID;
    static final String CONTAINER_TAGS_FILE_NAME = "containertags.json";
    static final String CONTAINER_ENTITY_TAGS_FILE_NAME = "containerentitytags.json";

    /** 纯客户端环境下由客户端入口提供的存档根目录解析器（整合服使用）。 */
    @FunctionalInterface
    public interface SaveRootProvider {
        @Nullable
        Path getSaveRoot();
    }

    /** 当前存档目录发生变化时由 {@link ContainerTags} 处理的回调。 */
    @FunctionalInterface
    public interface DirectoryChangeListener {
        void onSaveDirectoryChanged(@Nullable Path oldDirectory, @Nullable Path newDirectory);
    }

    @Nullable
    private static Path activeSaveDirectory;
    @Nullable
    private static volatile SaveRootProvider saveRootProvider;
    @Nullable
    private static volatile DirectoryChangeListener directoryChangeListener;

    private SaveDirectory() {
    }

    /** 在模组主入口调用：注册世界加载事件，进入存档时绑定该存档的容器状态目录。 */
    public static void registerServer() {
        synchronized (SaveDirectory.class) {
            activeSaveDirectory = null;
        }
        ServerWorldEvents.LOAD.register((server, world) -> bindSaveDirectory(server.getSavePath(WorldSavePath.ROOT)));
    }

    /** 客户端调用 */
    public static void registerClient() {
        synchronized (SaveDirectory.class) {
            activeSaveDirectory = null;
        }
        SaveDirectory.setSaveRootProvider(() -> {
            MinecraftClient client = MinecraftClient.getInstance();
            IntegratedServer server = client == null ? null : client.getServer();
            return server == null ? null : server.getSavePath(WorldSavePath.ROOT);
        });
    }

    public static void setSaveRootProvider(@Nullable SaveRootProvider provider) {
        saveRootProvider = provider;
    }

    public static void setDirectoryChangeListener(@Nullable DirectoryChangeListener listener) {
        directoryChangeListener = listener;
    }

    /** 供调试/兼容访问当前已绑定目录。 */
    @Nullable
    public static synchronized Path getActiveSaveDirectory() {
        return activeSaveDirectory;
    }

    /** 当前存档的方块容器状态文件路径；未绑定存档时返回 null。 */
    @Nullable
    public static synchronized Path containerTagsPath() {
        return activeSaveDirectory == null ? null : containerTagsPathIn(activeSaveDirectory);
    }

    /** 当前存档的实体容器状态文件路径；未绑定存档时返回 null。 */
    @Nullable
    public static synchronized Path containerEntityTagsPath() {
        return activeSaveDirectory == null ? null : containerEntityTagsPathIn(activeSaveDirectory);
    }

    static Path containerTagsPathIn(Path saveDirectory) {
        return saveDirectory.resolve(CONTAINER_TAGS_FILE_NAME);
    }

    static Path containerEntityTagsPathIn(Path saveDirectory) {
        return saveDirectory.resolve(CONTAINER_ENTITY_TAGS_FILE_NAME);
    }

    /** 为指定世界解析并绑定存档目录。 */
    public static boolean ensureForWorld(@Nullable World world) {
        return bindSaveDirectory(resolveSaveRoot(world));
    }

    /** 由客户端存档根目录提供器刷新（用于整合服）。 */
    public static void refreshFromProvider() {
        SaveRootProvider provider = saveRootProvider;
        if (provider != null) {
            bindSaveDirectory(provider.getSaveRoot());
        }
    }

    /**
     * 绑定存档根目录。目录变化时在锁外通知监听器，避免与 ContainerTags 锁顺序冲突。
     *
     * @param saveRoot 存档根目录（通常是 {@code <gameDir>/saves/<world>}）
     * @return 是否成功绑定到存档目录
     */
    public static boolean bindSaveDirectory(@Nullable Path saveRoot) {
        Path oldDirectory;
        Path newDirectory;

        synchronized (SaveDirectory.class) {
            if (saveRoot == null) {
                if (activeSaveDirectory == null) {
                    return false;
                }
                oldDirectory = activeSaveDirectory;
                activeSaveDirectory = null;
                newDirectory = null;
            } else {
                Path targetDirectory = saveRoot.resolve(DIRECTORY_NAME).normalize();
                if (targetDirectory.equals(activeSaveDirectory)) {
                    return true;
                }
                oldDirectory = activeSaveDirectory;
                activeSaveDirectory = targetDirectory;
                newDirectory = targetDirectory;
            }
        }

        DirectoryChangeListener listener = directoryChangeListener;
        if (listener != null) {
            listener.onSaveDirectoryChanged(oldDirectory, newDirectory);
        }
        return newDirectory != null;
    }

    @Nullable
    private static Path resolveSaveRoot(@Nullable World world) {
        if (world != null) {
            MinecraftServer server = world.getServer();
            if (server != null) {
                return server.getSavePath(WorldSavePath.ROOT);
            }
        }
        SaveRootProvider provider = saveRootProvider;
        return provider == null ? null : provider.getSaveRoot();
    }
}
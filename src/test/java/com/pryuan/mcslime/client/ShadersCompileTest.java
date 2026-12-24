package com.pryuan.mcslime.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceFeatures;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.DeviceLimits;
import com.mojang.renderpearl.api.device.DeviceType;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.device.HintsAndWorkarounds;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.mojang.renderpearl.backend.api.GpuDeviceBackend;
import com.mojang.renderpearl.frontend.shaders.PipelineBuilder;
import com.pryuan.mcslime.client.dimension.LabyrinthSkyDome;
import com.pryuan.mcslime.client.render.GlowRenderTypes;
import com.pryuan.mcslime.client.render.RainbowFlames;
import com.pryuan.mcslime.client.render.UnstableFilm;
import com.pryuan.mcslime.client.render.grass.GrassBladePipeline;
import com.pryuan.mcslime.client.render.grass.SwayingPlants;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * Every shader of the mod through the game's own front end: it compiles, its inputs fit the vertex format, its uniforms are ones the pipeline has and
 * its two stages fit each other. Without a window, so a graphics device stands in that keeps what it is given. A broken one would otherwise stop the
 * game while it loads, or, where the pipeline is optional, only write a line into the log.
 */
class ShadersCompileTest {
    private static final List<Consumer<RegisterRenderPipelinesEvent>> ALL = List.of(
            GrassBladePipeline::onRegisterPipelines, SwayingPlants::onRegisterPipelines, LabyrinthSkyDome::onRegisterPipelines, UnstableFilm::onRegisterPipelines,
            GlowRenderTypes::onRegisterPipelines, RainbowFlames::onRegisterPipelines);

    /** On both kinds of graphics device: with OpenGL's old depth range and without. */
    @Test
    void theyCompile() throws ReflectiveOperationException {
        compile(false);
        compile(true);
    }

    private static void compile(boolean zeroToOne) throws ReflectiveOperationException {
        DeviceInfo info = new DeviceInfo("stand-in", "", "", zeroToOne, "none", 1, new DeviceLimits(1, 256, 16384, 1L << 30, 1, 8, 1),
                new DeviceFeatures(true, zeroToOne, true, true, true, true, true, true), Set.of(), new HintsAndWorkarounds(false, false, false, false), DeviceType.OTHER);
        List<String> built = new ArrayList<>(), names = new ArrayList<>();
        GpuDevice device = standIn(GpuDevice.class, (self, method, args) -> method.getName().equals("getDeviceInfo") ? info : null);
        GpuDeviceBackend backend = standIn(GpuDeviceBackend.class, (self, method, args) -> switch (method.getName()) {
            case "getDeviceInfo" -> info;
            case "compilePipeline" -> {
                built.add(((BackendRenderPipeline.CreateInfo) args[0]).name());
                yield BackendRenderPipeline.Pending.NULL;
            }
            default -> null;
        });
        List<RenderPipeline> pipelines = new ArrayList<>();
        Constructor<?> event = RegisterRenderPipelinesEvent.class.getDeclaredConstructors()[0];
        event.setAccessible(true);
        RegisterRenderPipelinesEvent.Registrar registrar = (pipeline, optional) -> pipelines.add(pipeline);
        for (var register : ALL) register.accept((RegisterRenderPipelinesEvent) event.newInstance(registrar));
        assertFalse(pipelines.isEmpty());
        Field current = RenderSystem.class.getDeclaredField("DEVICE");
        current.setAccessible(true);
        Object before = current.get(null);
        current.set(null, device);
        try {
            PipelineBuilder builder = new PipelineBuilder(backend);
            for (RenderPipeline pipeline : pipelines) {
                names.add(pipeline.getLocation().toString());
                builder.compilePipeline(pipeline, new Files(), Runnable::run).join();
            }
        } finally {
            current.set(null, before);
        }
        assertEquals(names, built, "the log above says what is wrong with the missing ones");
    }

    private static <T> T standIn(Class<T> type, InvocationHandler does) {
        return type.cast(Proxy.newProxyInstance(ShadersCompileTest.class.getClassLoader(), new Class<?>[]{type}, does));
    }

    /** The shader files: the game's own out of its jar, the mod's as the resources have them. */
    private static final class Files implements ShaderSource {
        private static @Nullable String read(Identifier id, String folder, String ending) {
            String path = "assets/" + id.getNamespace() + "/shaders/" + folder + id.getPath() + ending;
            ZipFile jar = CoplanarFacesTest.jar();
            ZipEntry entry = jar == null ? null : jar.getEntry(path);
            try (InputStream in = entry == null ? ShadersCompileTest.class.getClassLoader().getResourceAsStream(path) : jar.getInputStream(entry)) {
                return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public @Nullable String getShader(Identifier id, ShaderType type) {
            return read(id, "", type == ShaderType.VERTEX ? ".vsh" : ".fsh");
        }

        @Override
        public @Nullable CachedIncludeSource getInclude(Identifier id) {
            String source = read(id, "include/", "");
            return source == null ? null : CachedIncludeSource.create(id, source);
        }

        @Override
        public void close() {}
    }
}

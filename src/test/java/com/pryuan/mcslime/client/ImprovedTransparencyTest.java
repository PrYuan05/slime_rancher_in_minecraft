package com.pryuan.mcslime.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.pryuan.mcslime.McSlimeMod;
import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.LineNumber;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.oit.OitPipelineSet;
import net.minecraft.client.renderer.oit.OitStage;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/**
 * With the video setting "improved transparency" the game draws all that is see-through in three steps, each with a pipeline of its own, and stops at
 * a render type that does not name them ({@code RenderSetup.setOitPipelines}). So the mod's compiled classes are looked through for every render setup
 * they build: one that blends has to name them, and they have to be ones that can stand in for its own pipeline.
 */
class ImprovedTransparencyTest {
    private static final String SETUP = "net/minecraft/client/renderer/rendertype/RenderSetup", BUILDER = SETUP + "$RenderSetupBuilder";

    /** A render setup that the mod builds. Its pipeline and its three steps are null where they are not read straight from a static field. */
    private static final class Setup {
        private final String where;
        private final @Nullable RenderPipeline pipeline;
        private boolean named;
        private @Nullable OitPipelineSet steps;

        private Setup(String where, @Nullable RenderPipeline pipeline) {
            this.where = where;
            this.pipeline = pipeline;
        }

        /** One whose pipeline the test cannot tell counts as see-through. */
        private boolean blends() {
            return pipeline == null || pipeline.getColorTargetStates().stream().anyMatch(target -> target != null && target.blendFunction().isPresent());
        }
    }

    @Test
    void everySeeThroughRenderTypeNamesItsThreeSteps() throws Exception {
        List<Setup> setups = setups();
        for (String known : List.of("LabyrinthSkyDome", "GlowRenderTypes", "RainbowFlames"))
            assertTrue(setups.stream().anyMatch(setup -> setup.where.contains(known)), "the search does not see the render types of " + known + " any more");
        assertEquals(List.of(), setups.stream().filter(setup -> setup.blends() && !setup.named).map(setup -> setup.where).toList(),
                "with improved transparency the game stops when it draws these: they need setOitPipelines");
    }

    /** They take the same vertices, textures and uniforms, and the game knows them: it only draws with pipelines that were registered. */
    @Test
    void theThreeStepsFitAndAreRegistered() throws Exception {
        Set<RenderPipeline> known = new HashSet<>(RenderPipelines.requiredPipelines());
        known.addAll(registeredByTheMod());
        for (Setup setup : setups()) {
            if (setup.steps == null) continue;
            for (OitStage stage : OitStage.values()) {
                RenderPipeline step = setup.steps.getPipeline(stage);
                String what = setup.where + ", " + step.getLocation();
                assertTrue(known.contains(step), what + " is not registered (registerOitPipelineSet)");
                if (setup.pipeline == null) continue;
                assertEquals(setup.pipeline.getVertexFormatBindings(), step.getVertexFormatBindings(), what);
                assertEquals(setup.pipeline.getPrimitiveTopology(), step.getPrimitiveTopology(), what);
                assertEquals(setup.pipeline.isCull(), step.isCull(), what);
                assertTrue(step.getBindGroupLayouts().containsAll(setup.pipeline.getBindGroupLayouts()), what + " lacks textures or uniforms");
            }
        }
    }

    private static List<Setup> setups() throws Exception {
        List<Setup> found = new ArrayList<>();
        for (ClassModel type : classesNaming(SETUP)) for (MethodModel method : type.methods()) if (method.code().isPresent()) {
            Setup open = null;
            Instruction before = null;
            int line = 0;
            for (CodeElement element : method.code().get()) {
                if (element instanceof LineNumber number) line = number.line();
                if (!(element instanceof Instruction instruction)) continue;
                if (instruction instanceof InvokeInstruction call) {
                    String owner = call.owner().asInternalName(), name = call.name().stringValue();
                    if (owner.equals(SETUP) && name.equals("builder")) {
                        open = new Setup(type.thisClass().asInternalName() + ":" + line, (RenderPipeline) staticValue(before));
                        found.add(open);
                    } else if (open != null && owner.equals(BUILDER) && name.equals("setOitPipelines")) {
                        open.named = true;
                        open.steps = (OitPipelineSet) staticValue(before);
                    } else if (owner.equals(BUILDER) && name.equals("createRenderSetup")) {
                        open = null;
                    }
                }
                before = instruction;
            }
        }
        return found;
    }

    private static @Nullable Object staticValue(@Nullable Instruction instruction) throws ReflectiveOperationException {
        if (!(instruction instanceof FieldInstruction read) || read.opcode() != Opcode.GETSTATIC) return null;
        Field field = Class.forName(read.owner().asInternalName().replace('/', '.')).getDeclaredField(read.name().stringValue());
        field.setAccessible(true);
        return field.get(null);
    }

    /** What the mod's own listeners hand to the game while it loads. */
    private static List<RenderPipeline> registeredByTheMod() throws Exception {
        List<RenderPipeline> pipelines = new ArrayList<>();
        RegisterRenderPipelinesEvent.Registrar registrar = (pipeline, optional) -> pipelines.add(pipeline);
        Constructor<?> event = RegisterRenderPipelinesEvent.class.getDeclaredConstructors()[0];
        event.setAccessible(true);
        String takesIt = "(L" + RegisterRenderPipelinesEvent.class.getName().replace('.', '/') + ";)V";
        for (ClassModel type : classesNaming("RegisterRenderPipelinesEvent")) for (MethodModel method : type.methods()) {
            if (!method.methodType().stringValue().equals(takesIt)) continue;
            Method listener = Class.forName(type.thisClass().asInternalName().replace('/', '.'))
                    .getDeclaredMethod(method.methodName().stringValue(), RegisterRenderPipelinesEvent.class);
            listener.setAccessible(true);
            listener.invoke(null, event.newInstance(registrar));
        }
        return pipelines;
    }

    /** The mod's classes that have this name somewhere in them; only those are worth reading. */
    private static List<ClassModel> classesNaming(String name) throws IOException, URISyntaxException {
        List<ClassModel> found = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of(McSlimeMod.class.getProtectionDomain().getCodeSource().getLocation().toURI()))) {
            for (Path file : files.filter(file -> file.toString().endsWith(".class")).toList()) {
                byte[] bytes = Files.readAllBytes(file);
                if (new String(bytes, StandardCharsets.ISO_8859_1).contains(name)) found.add(ClassFile.of().parse(bytes));
            }
        }
        return found;
    }
}

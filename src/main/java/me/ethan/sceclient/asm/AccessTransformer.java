package me.ethan.sceclient.asm;

import net.minecraft.launchwrapper.IClassTransformer;
import me.ethan.sceclient.launch.sceclientTweaker;
import org.spongepowered.asm.lib.*;

public class AccessTransformer implements IClassTransformer
{
    public byte[] transform(final String name, final String transformedName, final byte[] bytes) {
        if (bytes == null) return null;

        // Fix: GuiScreen.mc field is 'protected' in MCP-mapped dev environment,
        // but GuiConnecting$1 (anonymous Thread) cannot access it -> IllegalAccessError
        // Make the field public so GuiConnecting can connect to servers.
        if (transformedName.equals("net.minecraft.client.gui.GuiScreen")) {
            sceclientTweaker.logger.info("[AccessTransformer] Patching GuiScreen.mc field access...");
            final ClassReader reader = new ClassReader(bytes);
            final ClassWriter writer = new ClassWriter(0);
            final ClassVisitor visitor = new ClassVisitor(262144, writer) {
                @Override
                public FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
                    // Match both dev (mc) and obfuscated (field_73882_e) names
                    if ("mc".equals(name) || "field_73882_e".equals(name)) {
                        // Strip protected/private, add public
                        access = (access & ~Opcodes.ACC_PROTECTED & ~Opcodes.ACC_PRIVATE) | Opcodes.ACC_PUBLIC;
                        sceclientTweaker.logger.info("[AccessTransformer] Made GuiScreen.mc public.");
                    }
                    return super.visitField(access, name, desc, signature, value);
                }
            };
            reader.accept(visitor, 0);
            return writer.toByteArray();
        }
        return bytes;
    }
}

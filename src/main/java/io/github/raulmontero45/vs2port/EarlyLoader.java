package io.github.raulmontero45.vs2port;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import zone.rong.mixinbooter.IEarlyMixinLoader;

/**
 * Adds our Mixins. Having a loading plugin also puts our jar, with its Kotlin 2.1, on the classpath together with the
 * other early mods. Forgelin is one of those, so as a normal mod we would always come after its Kotlin 1.3.50.
 * Among early mods the file name decides, which is why ours starts with 0-.
 */
@IFMLLoadingPlugin.Name("VS2 Port")
@IFMLLoadingPlugin.MCVersion("1.12.2")
public class EarlyLoader implements IFMLLoadingPlugin, IEarlyMixinLoader {

    @Override public List<String> getMixinConfigs() { return Collections.singletonList("mixins.vs2port.json"); }
    @Override public String[] getASMTransformerClass() { return null; }
    @Override public String getModContainerClass() { return null; }
    @Override public String getSetupClass() { return null; }
    @Override public void injectData(Map<String, Object> data) { }
    @Override public String getAccessTransformerClass() { return null; }
}

import io.github.raulmontero45.vs2port.core.CoreHooks;
import io.github.raulmontero45.vs2port.core.DropTest;
import java.nio.file.Paths;
import java.util.Collections;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.VsiCoreFactory;
import org.valkyrienskies.core.internal.physics.blockstates.VsiBlockState;

/** Runs the drop test on vs-core alone, without Minecraft: gradlew -p core-check run */
public class CoreCheck {
    public static void main(String[] args) throws Exception {
        System.out.println("Java " + System.getProperty("java.version"));
        VsiCore core = VsiCoreFactory.getInstance().newVsCoreServer(
            new CoreHooks(false, Paths.get("build/config"), () -> null));
        VsiBlockState stone = DropTest.fullCube(core);
        core.registerBlockStates(Collections.singletonList(stone));
        DropTest test = new DropTest(core, stone, s -> System.out.println("[drop test] " + s));
        Boolean result;
        while ((result = test.tick()) == null) Thread.sleep(50);
        System.exit(result ? 0 : 1);
    }
}

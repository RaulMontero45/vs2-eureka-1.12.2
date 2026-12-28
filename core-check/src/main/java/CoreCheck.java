import io.github.raulmontero45.vs2port.core.CoreHooks;
import io.github.raulmontero45.vs2port.core.DropTest;
import java.nio.file.Paths;
import java.util.Collections;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.VsiCoreFactory;
import org.valkyrienskies.core.internal.physics.blockstates.VsiBlockState;

/**
 * Runs the drop test on vs-core alone, without Minecraft: gradlew -p core-check run
 * Add --args=client to use the core the way a player's game does. It starts paused there, unlike on a server.
 */
public class CoreCheck {
    public static void main(String[] args) throws Exception {
        boolean client = args.length > 0 && args[0].equals("client");
        System.out.println("Java " + System.getProperty("java.version") + ", " + (client ? "client" : "server") + " core");
        CoreHooks hooks = new CoreHooks(client, Paths.get("build/config"), () -> null);
        VsiCoreFactory factory = VsiCoreFactory.getInstance();
        VsiCore core = client ? factory.newVsCoreClient(hooks) : factory.newVsCoreServer(hooks);
        VsiBlockState stone = DropTest.fullCube(core);
        core.registerBlockStates(Collections.singletonList(stone));
        DropTest test = new DropTest(core, stone, s -> System.out.println("[drop test] " + s));
        Boolean result;
        while ((result = test.tick()) == null) Thread.sleep(50);
        System.exit(result ? 0 : 1);
    }
}

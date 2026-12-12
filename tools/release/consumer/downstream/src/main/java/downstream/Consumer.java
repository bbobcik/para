package downstream;

import example.State;
import example.generated.StateCodec;

final class Consumer {

    public static void main(String[] args) {
        if (!"pending".equals(StateCodec.toExternal(State.WAITING))) {
            throw new AssertionError("Unexpected external code");
        }
        if (Consumer.class.getResource("/cz/auderis/para/enums/Code.class") != null) {
            throw new AssertionError("para-core leaked onto the runtime classpath");
        }
    }
}

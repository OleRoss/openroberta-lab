package de.fhg.iais.roberta.hardware;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Hardware description for the L293D motor shield.
 *
 * The shield uses four PWM pins for its motor outputs and four shared control
 * pins for the shift register. Adding any motor therefore reserves the complete
 * shield pin footprint.
 */
public final class L293DMotorShield {
    public enum Port {
        M1("11"),
        M2("3"),
        M3("6"),
        M4("5");

        private final String pwmPin;

        Port(String pwmPin) {
            this.pwmPin = pwmPin;
        }

        public String getPwmPin() {
            return this.pwmPin;
        }
    }

    /**
     * The PWM pins of these ports are driven by timer 2 of the ATmega328P (uno and nano)
     */
    private static final Set<Port> TIMER2_PORTS = Collections.unmodifiableSet(EnumSet.of(Port.M1, Port.M2));
    private static final Set<String> CONTROL_PINS =
        Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList("4", "7", "8", "12")));
    private static final Set<String> OCCUPIED_PINS = createOccupiedPins();

    private L293DMotorShield() {
    }

    public static Optional<Port> getPort(String portName) {
        return Arrays.stream(Port.values()).filter(port -> port.name().equals(portName)).findFirst();
    }

    /**
     * @return the ports, whose speed can be controlled by the given robot. The uno wifi rev2 has no PWM on the pin used by M1.
     */
    public static Set<Port> getSupportedPorts(String robot) {
        return robot.equals("unowifirev2") ? EnumSet.complementOf(EnumSet.of(Port.M1)) : EnumSet.allOf(Port.class);
    }

    public static boolean usesTimer2(String portName) {
        return getPort(portName).filter(TIMER2_PORTS::contains).isPresent();
    }

    public static Set<String> getOccupiedPins() {
        return OCCUPIED_PINS;
    }

    private static Set<String> createOccupiedPins() {
        Set<String> occupiedPins = new LinkedHashSet<>(CONTROL_PINS);
        Arrays.stream(Port.values()).map(Port::getPwmPin).forEach(occupiedPins::add);
        return Collections.unmodifiableSet(occupiedPins);
    }
}

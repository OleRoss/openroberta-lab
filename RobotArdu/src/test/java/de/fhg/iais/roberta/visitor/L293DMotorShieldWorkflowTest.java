package de.fhg.iais.roberta.visitor;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import org.junit.Test;

import de.fhg.iais.roberta.components.Project;
import de.fhg.iais.roberta.syntax.actors.arduino.L293DMotorRunAction;
import de.fhg.iais.roberta.syntax.configuration.ConfigurationComponent;
import de.fhg.iais.roberta.syntax.lang.expr.NumConst;
import de.fhg.iais.roberta.syntax.sensor.generic.InfraredSensor;
import de.fhg.iais.roberta.typecheck.NepoInfo;
import de.fhg.iais.roberta.util.ast.BlocklyProperties;
import de.fhg.iais.roberta.util.ast.ExternalSensorBean;
import de.fhg.iais.roberta.util.syntax.SC;
import de.fhg.iais.roberta.worker.codegen.ArduinoCxxGeneratorWorker;
import de.fhg.iais.roberta.worker.validate.ArduinoValidatorAndCollectorWorker;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class L293DMotorShieldWorkflowTest extends WorkflowTestHelper {

    public L293DMotorShieldWorkflowTest() {
        useRobot("uno");
    }

    @Test
    public void motorsAtAllPorts_areValid() {
        addMotor("M1");
        addMotor("M2");
        addMotor("M3");
        addMotor("M4");

        assertNoConfigurationError(executeWorkflow());
    }

    @Test
    public void motorsAtTheSamePort_overlap() {
        addComponent(SC.L293D_MOTOR, "left", "PORT", "M1");
        addComponent(SC.L293D_MOTOR, "right", "PORT", "M1");

        assertConfigurationErrors(executeWorkflow(), "CONFIGURATION_ERROR_OVERLAPPING_PORTS", "left", "right");
    }

    @Test
    public void componentAtControlPin_overlapsWithShield() {
        addMotor("M3");
        addComponent(SC.LED, "led", "INPUT", "12");

        assertConfigurationErrors(executeWorkflow(), "CONFIGURATION_ERROR_OVERLAPPING_PORTS", "M3");
    }

    @Test
    public void buzzer_conflictsWithMotorsUsingTheSameTimer() {
        addMotor("M1");
        addMotor("M3");
        addComponent(SC.BUZZER, "buzzer", "+", "10");

        assertConfigurationErrors(executeWorkflow(), "CONFIGURATION_ERROR_TIMER_CONFLICT", "M1", "buzzer");
    }

    @Test
    public void buzzer_canBeUsedWithMotorsUsingAnotherTimer() {
        addMotor("M3");
        addMotor("M4");
        addComponent(SC.BUZZER, "buzzer", "+", "10");

        assertNoConfigurationError(executeWorkflow());
    }

    @Test
    public void buzzer_canBeUsedWithAllMotorsOnMega() {
        useRobot("mega");
        addMotor("M1");
        addMotor("M2");
        addComponent(SC.BUZZER, "buzzer", "+", "10");

        assertNoConfigurationError(executeWorkflow());
    }

    @Test
    public void infraredAndServo_conflictWithMotorsUsingTimer2() {
        addMotor("M2");
        addComponent(SC.SERVOMOTOR, "servo", "PULSE", "10");
        addComponent(SC.INFRARED, "ir", "OUTPUT", "2");

        assertConfigurationErrors(executeWorkflow(), "CONFIGURATION_ERROR_TIMER_CONFLICT", "M2", "servo", "ir");
    }

    @Test
    public void infrared_usesTimer1IfTimer2IsUsedByMotor() {
        addMotor("M2");
        assertTrue(generateProgramWithInfrared().contains("#define IR_USE_AVR_TIMER1"));
    }

    @Test
    public void infrared_usesDefaultTimerIfTimer2IsNotUsedByMotor() {
        addMotor("M3");
        assertFalse(generateProgramWithInfrared().contains("#define IR_USE_AVR_TIMER"));
    }

    @Test
    public void motorM1_isNotSupportedByUnoWifiRev2() {
        useRobot("unowifirev2");
        addMotor("M1");
        addMotor("M2");

        assertConfigurationErrors(executeWorkflow(), "CONFIGURATION_ERROR_MISSING_PIN", "M1");
    }

    @Test
    public void runAction_withoutConfiguredMotor() {
        L293DMotorRunAction runAction = new L293DMotorRunAction(bp, "M1", new NumConst(null, "50"));
        phrases.add(runAction);

        executeWorkflow();

        assertHasNepoInfo(runAction, NepoInfo.Severity.ERROR, "CONFIGURATION_ERROR_ACTOR_MISSING");
    }

    private void useRobot(String robotName) {
        setupRobotFactory(robotName);
        workerChain = Collections.singletonList(new ArduinoValidatorAndCollectorWorker());
    }

    private String generateProgramWithInfrared() {
        workerChain = Arrays.asList(new ArduinoValidatorAndCollectorWorker(), new ArduinoCxxGeneratorWorker());
        addComponent(SC.INFRARED, "ir", "OUTPUT", "2");
        phrases.add(new InfraredSensor(bp, new ExternalSensorBean("ir", SC.VALUE, "", null)));

        Project project = executeWorkflow();

        assertNoConfigurationError(project);
        return project.getSourceCodeBuilder().toString();
    }

    private void addMotor(String port) {
        addComponent(SC.L293D_MOTOR, port, "PORT", port);
    }

    private void addComponent(String type, String name, String property, String pin) {
        Map<String, String> properties = new HashMap<>();
        properties.put(property, pin);
        configurationComponents
            .add(new ConfigurationComponent(type, "CONFIGURATION_ACTOR", name, name, properties, BlocklyProperties.make(type, name, null), 0, 0));
    }

    private static void assertNoConfigurationError(Project project) {
        assertTrue(project.getConfAnnotationList().toString(), project.getConfAnnotationList().isEmpty());
    }

    private static void assertConfigurationErrors(Project project, String expectedError, String... expectedBlockIds) {
        assertEquals(new HashSet<>(Arrays.asList(expectedBlockIds)), project.getConfAnnotationList().keySet());
        project.getConfAnnotationList().values().forEach(error -> assertTrue(error.toString(), error.toString().contains(expectedError)));
    }
}

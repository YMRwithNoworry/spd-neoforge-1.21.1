package com.example.spd.entity;

import com.lowdragmc.entitystudio.core.statetree.StateTree;
import com.lowdragmc.entitystudio.core.statetree.StateTreeCompiler;
import com.lowdragmc.entitystudio.core.statetree.StateTreeCompilerLog;
import com.lowdragmc.entitystudio.core.statetree.StateTreeConditionBase;
import com.lowdragmc.entitystudio.core.statetree.StateTreeEditorData;
import com.lowdragmc.entitystudio.core.statetree.StateTreeExecutionContext;
import com.lowdragmc.entitystudio.core.statetree.StateTreeInstanceData;
import com.lowdragmc.entitystudio.core.statetree.StateTreeRunStatus;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTaskBase;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTransitionResult;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTypes.TransitionTrigger;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTypes.TransitionType;

/** The saved cycle tick selects the correct animation again after a chunk reload. */
final class ChamberCycle {
    private static final StateTree TREE = compile();
    private final StateTreeExecutionContext context;

    ChamberCycle(CloningChamber chamber) {
        context = new StateTreeExecutionContext(chamber, TREE, new StateTreeInstanceData());
        context.start();
    }

    void tick() {
        context.tick(.05F);
    }

    void stop() {
        context.stop();
    }

    private static StateTree compile() {
        var data = new StateTreeEditorData();
        var root = data.addRootState();
        for (var phase : CloningChamber.Phase.values()) {
            var state = root.addChildState(phase.name());
            var condition = new InPhase();
            condition.phase = phase;
            state.addEnterCondition(condition);
            state.addTask(new Advance());
            state.addTransition(TransitionTrigger.ON_STATE_COMPLETED, TransitionType.GOTO_STATE, root);
        }
        var log = new StateTreeCompilerLog();
        var tree = new StateTreeCompiler(log).compile(data);
        if (tree == null) throw new IllegalStateException("Cloning chamber: " + log.messages());
        return tree;
    }

    public static final class InPhase extends StateTreeConditionBase {
        public CloningChamber.Phase phase;

        @Override
        public boolean testCondition(StateTreeExecutionContext context) {
            return ((CloningChamber) context.getOwner()).nextPhase() == phase;
        }
    }

    public static final class Advance extends StateTreeTaskBase {
        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult transition) {
            var machine = (CloningChamber) context.getOwner();
            machine.beginPhase(machine.nextPhase());
            return StateTreeRunStatus.RUNNING;
        }

        @Override
        public StateTreeRunStatus tick(StateTreeExecutionContext context, float deltaTime) {
            var machine = (CloningChamber) context.getOwner();
            machine.advance();
            return machine.phase() == machine.nextPhase() ? StateTreeRunStatus.RUNNING : StateTreeRunStatus.SUCCEEDED;
        }
    }
}

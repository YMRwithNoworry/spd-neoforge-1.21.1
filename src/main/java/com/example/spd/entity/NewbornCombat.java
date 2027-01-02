package com.example.spd.entity;

import com.example.spd.entity.NewbornEntity.Action;
import com.lowdragmc.entitystudio.core.statetree.StateTree;
import com.lowdragmc.entitystudio.core.statetree.StateTreeCompiler;
import com.lowdragmc.entitystudio.core.statetree.StateTreeCompilerLog;
import com.lowdragmc.entitystudio.core.statetree.StateTreeConditionBase;
import com.lowdragmc.entitystudio.core.statetree.StateTreeEditorData;
import com.lowdragmc.entitystudio.core.statetree.StateTreeEditorState;
import com.lowdragmc.entitystudio.core.statetree.StateTreeExecutionContext;
import com.lowdragmc.entitystudio.core.statetree.StateTreeInstanceData;
import com.lowdragmc.entitystudio.core.statetree.StateTreeRunStatus;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTaskBase;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTransitionResult;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTypes.TransitionTrigger;
import com.lowdragmc.entitystudio.core.statetree.StateTreeTypes.TransitionType;

/** Only the compiled decisions are shared. Each hostile Newborn runs its own tree. */
final class NewbornCombat {
    private static final StateTree TREE = compile();
    private final StateTreeExecutionContext context;

    NewbornCombat(NewbornEntity boss) {
        context = new StateTreeExecutionContext(boss, TREE, new StateTreeInstanceData());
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
        var choose = root.addChildState("Select attack");
        var pulse = attack(choose, Action.PULSE);
        var lock = attack(choose, Action.LOCK);
        var cage = attack(choose, Action.CAGE);
        var pursue = task(choose, Action.PURSUE);
        var dash = task(root, Action.DASH);
        var followUp = root.addChildState("Reacquire after dash");
        var secondLock = task(followUp, Action.LOCK);
        secondLock.addEnterCondition(new Guard(Action.DASH));
        var recover = task(followUp, Action.RECOVER);
        var impact = task(root, Action.IMPACT);

        then(pursue, choose);
        then(pulse, impact);
        then(impact, recover);
        then(cage, recover);
        then(lock, dash);
        then(dash, followUp);
        then(secondLock, dash);
        then(recover, choose);

        var log = new StateTreeCompilerLog();
        var tree = new StateTreeCompiler(log).compile(data);
        if (tree == null) throw new IllegalStateException("Newborn StateTree: " + log.messages());
        return tree;
    }

    private static StateTreeEditorState attack(StateTreeEditorState parent, Action action) {
        var state = task(parent, action);
        state.addEnterCondition(new Guard(action));
        return state;
    }

    private static void then(StateTreeEditorState from, StateTreeEditorState to) {
        from.addTransition(TransitionTrigger.ON_STATE_COMPLETED, TransitionType.GOTO_STATE, to);
    }

    private static StateTreeEditorState task(StateTreeEditorState parent, Action action) {
        var state = parent.addChildState(action.name());
        state.addTask(new Step(action));
        return state;
    }

    // EntityStudio copies node templates via the no-argument constructor.
    public static final class Step extends StateTreeTaskBase {
        public Action action;

        public Step() {}

        Step(Action action) {
            this.action = action;
        }

        @Override
        public StateTreeRunStatus enterState(StateTreeExecutionContext context, StateTreeTransitionResult result) {
            ((NewbornEntity) context.getOwner()).enterAction(action);
            return StateTreeRunStatus.RUNNING;
        }

        @Override
        public StateTreeRunStatus tick(StateTreeExecutionContext context, float deltaTime) {
            return ((NewbornEntity) context.getOwner()).advanceAction(action)
                    ? StateTreeRunStatus.SUCCEEDED : StateTreeRunStatus.RUNNING;
        }
    }

    public static final class Guard extends StateTreeConditionBase {
        public Action action;

        public Guard() {}

        Guard(Action action) {
            this.action = action;
        }

        @Override
        public boolean testCondition(StateTreeExecutionContext context) {
            return ((NewbornEntity) context.getOwner()).ready(action);
        }
    }
}

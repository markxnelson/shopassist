package com.example.shopassist.workflow;

import java.util.ArrayList;
import java.util.List;

public class InMemoryWorkflowEventPublisher implements WorkflowEventPublisher {

    private final List<WorkflowEvent> events = new ArrayList<>();

    @Override
    public void publish(WorkflowEvent event) {
        events.add(event);
    }

    public List<WorkflowEvent> events() {
        return List.copyOf(events);
    }
}

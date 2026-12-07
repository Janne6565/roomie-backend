package com.janne6565.roomie.model.core;

/** What a person may do with an apartment. The owner is not a membership; members are the rest. */
public enum AccessRole {
    OWNER,
    EDITOR,
    VIEWER;

    public boolean canEdit() {
        return this != VIEWER;
    }
}

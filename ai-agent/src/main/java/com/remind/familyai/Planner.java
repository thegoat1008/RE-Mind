package com.remind.familyai;

public interface Planner {
    Models.ModelPlan plan(Models.Context context);
    String provider();
    boolean configured();
}

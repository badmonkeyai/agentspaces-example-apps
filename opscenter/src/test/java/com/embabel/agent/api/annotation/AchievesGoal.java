package com.embabel.agent.api.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Test-scope stand-in for Embabel's annotation, so the bridge can generate an agent without Embabel. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface AchievesGoal {
    String description() default "";
}

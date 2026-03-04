package hums.sensor;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Bidirectional requirements traceability annotation aligned with DOORS methodology.
 * Applied to classes and methods to trace implementation back to system requirements.
 *
 * @see <a href="https://en.wikipedia.org/wiki/Dynamic_Object-Oriented_Requirements_System">DOORS</a>
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD, ElementType.CONSTRUCTOR})
public @interface RequirementTrace {

    /**
     * One or more requirement IDs this element satisfies (e.g. "REQ-HUMS-001").
     */
    String[] id();

    /**
     * Optional free-text rationale explaining how the requirement is satisfied.
     */
    String rationale() default "";
}

package a2w;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The superclass a framework class really has, when source cannot name it as one: a JDK class whose constructors are
 * package-private (java.util.IllegalFormatException). The class is written extending that class's own superclass, and
 * the linker makes it extend the named class, calling its constructor of the same signature.
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.TYPE)
public @interface Super {
  /** internal name, e.g. "java/util/IllegalFormatException" */
  String value();
}

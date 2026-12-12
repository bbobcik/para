package cz.auderis.para.test.junit;

import org.junit.jupiter.api.ClassOrderer;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.TestClassOrder;
import org.junit.jupiter.api.TestMethodOrder;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Applies Jupiter's {@link org.junit.jupiter.api.Order} ordering to test
 * methods and nested test classes. The smallest order runs first.
 *
 * <p>Use this annotation for a deliberate sequence of integration steps.
 * It does not impose an order on unrelated top-level test classes or
 * provide a lock for shared state. Give each step a distinct order when
 * the sequence matters.
 *
 * @since 1.0.0
 */
@Target({ElementType.TYPE, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestClassOrder(ClassOrderer.OrderAnnotation.class)
public @interface OrderedExecution {
}

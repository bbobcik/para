package cz.auderis.para.processor.defaults;

import cz.auderis.para.processor.PriorityCodec;
import cz.auderis.para.processor.defaults.child.NestedCodec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PackageDefaultsTest {

    @Test
    void shouldInheritPackageOptionsForAnnotatedEnums() {
        // When
        final Priority value = PriorityCodec.fromJson("high");

        // Then
        assertThat(value).isEqualTo(Priority.HIGH);
        assertThat(PriorityCodec.publicDescriptors()).hasSize(2);
        assertThatThrownBy(() -> PriorityCodec.class.getMethod("fromStorage", String.class))
                .isInstanceOf(NoSuchMethodException.class);
    }

    @Test
    void shouldRestoreBuiltInDefaultsWithoutDroppingOtherPackageOptions() {
        // Given
        final var converter = new VisibilityJpaConverter();

        // When
        final Visibility value = converter.convertToEntityAttribute("PUBLIC");

        // Then
        assertThat(value).isEqualTo(Visibility.PUBLIC);
        assertThat(VisibilityCodec.publicDescriptors()).hasSize(2);
        assertThatThrownBy(() -> VisibilityCodec.fromJson("public")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldResolveExplicitInheritLikeAnOmittedMode() {
        // When / Then
        assertThat(ExplicitCodec.fromJson("yes")).isEqualTo(Explicit.YES);
        assertThatThrownBy(() -> ExplicitCodec.class.getMethod("fromStorage", String.class))
                .isInstanceOf(NoSuchMethodException.class);
    }

    @Test
    void shouldIgnoreUnmarkedEnums() {
        // When / Then
        assertThat(Unmarked.class.getResource("UnmarkedCodec.class")).isNull();
        assertThat(PriorityCodec.class.getResource("UnmarkedCodec.class")).isNull();
    }

    @Test
    void shouldKeepSubpackagesIndependent() {
        // When / Then
        assertThat(NestedCodec.publicDescriptors()).isEmpty();
        assertThatThrownBy(() -> NestedCodec.fromJson("child")).isInstanceOf(IllegalArgumentException.class);
    }
}

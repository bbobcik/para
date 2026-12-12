package cz.auderis.para.processor;

import cz.auderis.para.processor.wire.OrderStatusCodec;
import cz.auderis.para.processor.wire.OrderStatusJpaConverter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdapterTest {

    @Test
    void shouldPreserveSqlNullAndRoundTripStorageKeys() {
        // Given
        final var converter = new OrderStatusJpaConverter();

        // When
        final String stored = converter.convertToDatabaseColumn(OrderStatus.OPEN);

        // Then
        assertThat(stored).isEqualTo("P");
        assertThat(converter.convertToEntityAttribute(stored)).isEqualTo(OrderStatus.OPEN);
        assertThat(converter.convertToEntityAttribute(null)).isNull();
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThatThrownBy(() -> converter.convertToEntityAttribute("pending"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldUseJacksonAliasesOnlyForDecoding() {
        // When
        final OrderStatus status = OrderStatusCodec.fromJson("working");

        // Then
        assertThat(status).isEqualTo(OrderStatus.OPEN);
        assertThat(OrderStatusCodec.fromJson("open")).isEqualTo(status);
        assertThat(OrderStatusCodec.toJson(status)).isEqualTo("in-progress");
        assertThat(OrderStatusCodec.toExternal(status)).isEqualTo("pending");
        assertThatThrownBy(() -> OrderStatusCodec.fromJson("WORKING")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldDescribeAllConstantsInDeclarationOrder() {
        // When
        final java.util.List<OrderStatusCodec.Descriptor> descriptors = OrderStatusCodec.publicDescriptors();

        // Then
        assertThat(descriptors).extracting(OrderStatusCodec.Descriptor::id).containsExactly("pending", "DONE");
        assertThat(descriptors.getFirst().name()).isEqualTo("Pending");
    }
}

/** Fixtures for package-scoped defaults and explicit overrides. */
@CodedEnum(converterPackageRef = OrderStatus.class,
        generateDbConverter = GenerationMode.DISABLED,
        generateJsonConverter = JsonGenerationMode.LENIENT,
        generatePublicDescriptorConverter = DescriptorGenerationMode.ALL)
package cz.auderis.para.processor.defaults;

import cz.auderis.para.enums.CodedEnum;
import cz.auderis.para.enums.GenerationMode;
import cz.auderis.para.enums.DescriptorGenerationMode;
import cz.auderis.para.enums.JsonGenerationMode;
import cz.auderis.para.processor.OrderStatus;

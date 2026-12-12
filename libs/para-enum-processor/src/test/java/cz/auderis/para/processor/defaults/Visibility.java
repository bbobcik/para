package cz.auderis.para.processor.defaults;

import cz.auderis.para.enums.CodedEnum;
import cz.auderis.para.enums.GenerationMode;
import cz.auderis.para.enums.JsonGenerationMode;

@CodedEnum(converterPackage = "", generateDbConverter = GenerationMode.ENABLED, generateJpaConverter = GenerationMode.ENABLED,
        generateJsonConverter = JsonGenerationMode.EXACT)
enum Visibility {
    PRIVATE,
    PUBLIC
}

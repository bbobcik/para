package cz.auderis.para.processor.defaults;

import cz.auderis.para.enums.CodedEnum;
import cz.auderis.para.enums.GenerationMode;

@CodedEnum(converterPackage = "", generateDbConverter = GenerationMode.INHERIT)
enum Explicit {
    YES
}

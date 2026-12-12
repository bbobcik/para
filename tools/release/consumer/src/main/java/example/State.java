package example;

import cz.auderis.para.enums.Code;
import cz.auderis.para.enums.CodedEnum;
import cz.auderis.para.enums.GenerationMode;

@CodedEnum(generateDbConverter = GenerationMode.ENABLED)
public enum State {
    @Code(storage = "P", external = "pending")
    WAITING
}

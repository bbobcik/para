package cz.auderis.para.processor;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import cz.auderis.para.enums.CodedEnum;
import cz.auderis.para.enums.GenerationMode;
import cz.auderis.para.enums.DatabaseCode;
import cz.auderis.para.enums.DescriptorGenerationMode;
import cz.auderis.para.enums.PublicCode;

@CodedEnum(converterPackage = "cz.auderis.para.processor.wire", generateJpaConverter = GenerationMode.ENABLED,
        generatePublicDescriptorConverter = DescriptorGenerationMode.ALL)
public enum OrderStatus {
    @JsonProperty("in-progress")
    @JsonAlias({"working", "open"})
    @DatabaseCode("P")
    @PublicCode(id = "pending", name = "Pending")
    OPEN,
    DONE
}

package com.davidsonaguiar.orderservice.api.config;

import com.davidsonaguiar.common.tmf681.enums.CommunicationState;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

@Component
public class StringToCommunicationStateConverter implements Converter<String, CommunicationState> {

    @Override
    public CommunicationState convert(String source) {
        return CommunicationState.fromValue(source);
    }
}
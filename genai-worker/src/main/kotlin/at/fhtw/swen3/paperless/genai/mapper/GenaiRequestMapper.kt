package at.fhtw.swen3.paperless.genai.mapper

import at.fhtw.swen3.paperless.genai.dto.GenaiRequestDTO
import at.fhtw.swen3.paperless.genai.model.GenaiRequest
import org.mapstruct.InjectionStrategy
import org.mapstruct.Mapper
import org.mapstruct.MappingConstants
import org.mapstruct.ReportingPolicy

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    unmappedTargetPolicy = ReportingPolicy.ERROR,
)
interface GenaiRequestMapper {
    fun fromDto(dto: GenaiRequestDTO): GenaiRequest
}

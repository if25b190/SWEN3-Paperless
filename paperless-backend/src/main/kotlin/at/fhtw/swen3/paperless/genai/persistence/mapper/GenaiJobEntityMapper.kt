package at.fhtw.swen3.paperless.genai.persistence.mapper

import at.fhtw.swen3.paperless.common.mapper.MappingConverters
import at.fhtw.swen3.paperless.genai.entity.GenaiJobEntity
import at.fhtw.swen3.paperless.genai.model.GenaiJob
import org.mapstruct.InjectionStrategy
import org.mapstruct.Mapper
import org.mapstruct.Mapping
import org.mapstruct.MappingConstants
import org.mapstruct.ReportingPolicy

@Mapper(
    componentModel = MappingConstants.ComponentModel.SPRING,
    injectionStrategy = InjectionStrategy.CONSTRUCTOR,
    uses = [MappingConverters::class],
    unmappedTargetPolicy = ReportingPolicy.ERROR,
)
interface GenaiJobEntityMapper {

    @Mapping(target = "id", source = "id", qualifiedByName = ["requireNotNull"])
    fun toModel(entity: GenaiJobEntity): GenaiJob

    fun toEntity(job: GenaiJob): GenaiJobEntity =
        GenaiJobEntity(
            documentId = job.documentId,
            ocrContent = job.ocrContent,
            attemptId = job.attemptId,
            attempts = job.attempts,
            availableAt = job.availableAt,
        )
}

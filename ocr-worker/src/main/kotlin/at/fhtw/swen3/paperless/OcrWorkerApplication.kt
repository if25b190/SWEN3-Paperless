package at.fhtw.swen3.paperless

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class OcrWorkerApplication

fun main(args: Array<String>) {
    runApplication<OcrWorkerApplication>(*args)
}

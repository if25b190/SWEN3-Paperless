package at.fhtw.swen3.paperless

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class GenaiWorkerApplication

fun main(args: Array<String>) {
    runApplication<GenaiWorkerApplication>(*args)
}

package com.vanipy.kemas.ui

import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.lang.reflect.Proxy

/**
 * Composition tracing, on, for the length of one test.
 *
 * The Compose compiler wraps every composable body in a tracing branch that only runs when a tracer
 * is installed. A test that installs one exercises that path for real instead of leaving it in the
 * report as a branch nothing reaches. The tracer type is internal to Compose, so this reaches it
 * reflectively and puts the static back afterwards, leaving the rest of the suite untouched.
 */
class CompositionTracingRule : TestRule {
    val events = mutableListOf<String>()

    private val tracer: Any by lazy {
        Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(Class.forName("androidx.compose.runtime.CompositionTracer")),
        ) { _, method, args ->
            when (method.name) {
                "isTraceInProgress" -> true
                "traceEventStart" -> {
                    events.add(args?.getOrNull(3)?.toString() ?: "")
                    null
                }
                "traceEventEnd" -> null
                else -> null
            }
        }
    }

    override fun apply(base: Statement, description: Description): Statement =
        object : Statement() {
            override fun evaluate() {
                val companion = Class.forName("androidx.compose.runtime.Composer")
                    .getField("Companion").get(null)!!
                companion.javaClass.methods.first { it.name == "setTracer" }.invoke(companion, tracer)
                try {
                    base.evaluate()
                } finally {
                    val field = Class.forName("androidx.compose.runtime.ComposerKt")
                        .getDeclaredField("compositionTracer")
                    field.isAccessible = true
                    field.set(null, null)
                }
            }
        }
}

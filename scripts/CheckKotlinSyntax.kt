import com.intellij.openapi.util.Disposer
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import java.io.File
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.psi.KtPsiFactory

@OptIn(org.jetbrains.kotlin.K1Deprecation::class, CompilerConfiguration.Internals::class)
fun main(args: Array<String>) {
    val disposable = Disposer.newDisposable()
    try {
        val environment = KotlinCoreEnvironment.createForProduction(disposable, CompilerConfiguration(), EnvironmentConfigFiles.JVM_CONFIG_FILES)
        val factory = KtPsiFactory(environment.project)
        val files = File(args.single()).walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "kts") && "build" !in it.toPath().map { part -> part.toString() } }.toList()
        var errors = 0
        files.forEach { source ->
            val file = factory.createFile(source.name, source.readText())
            PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java).forEach { error ->
                val line = file.text.take(error.textOffset).count { it == '\n' } + 1
                System.err.println("${source.path}:$line: ${error.errorDescription}")
                errors++
            }
        }
        check(errors == 0) { "$errors Kotlin syntax errors" }
        println("PASS: parsed ${files.size} Kotlin and Gradle Kotlin files (syntax only; not Android compilation)")
    } finally { Disposer.dispose(disposable) }
}


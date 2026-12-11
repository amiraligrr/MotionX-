package ir.amiraligrr.motionx.core.common

sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>

    companion object {
        fun <T> success(value: T): AppResult<T> = Success(value)
        fun failure(message: String, cause: Throwable? = null): AppResult<Nothing> =
            Failure(AppError(message, cause))
    }
}

data class AppError(
    val message: String,
    val cause: Throwable? = null,
)

fun <T> runResult(block: () -> T): AppResult<T> =
    try {
        AppResult.Success(block())
    } catch (t: Throwable) {
        AppResult.Failure(AppError(t.message ?: t::class.java.simpleName, t))
    }

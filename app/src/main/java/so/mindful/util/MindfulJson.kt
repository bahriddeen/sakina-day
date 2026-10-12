package so.mindful.util

import kotlinx.serialization.json.Json

val MindfulJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    classDiscriminator = "type"
}

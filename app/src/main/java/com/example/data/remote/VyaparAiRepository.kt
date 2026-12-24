package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.BhkType
import com.example.data.model.EnquiryEntity
import com.example.data.model.FlatmateListingEntity
import com.example.data.model.FurnishingStatus
import com.example.data.model.ImportMessageClass
import com.example.data.model.ImportParserAndValidator
import com.example.data.model.IndiaFormatting
import com.example.data.model.OccupancyType
import com.example.data.model.PropertyCategory
import com.example.data.model.PropertyEntity
import com.example.data.model.RoomSharingType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "VyaparAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

sealed interface AiUiState<out T> {
    data object Idle : AiUiState<Nothing>
    data object Loading : AiUiState<Nothing>
    data class Streaming(val partialText: String) : AiUiState<Nothing>
    data class Success<T>(val data: T) : AiUiState<T>
    data class Error(val message: String) : AiUiState<Nothing>
}

data class InterpretedRequirement(
    val category: PropertyCategory,
    val bhkPreference: BhkType = BhkType.NOT_APPLICABLE,
    val city: String,
    val preferredLocalities: String,
    val minAreaSqFt: Int,
    val maxAreaSqFt: Int,
    val minBudgetInr: Long,
    val maxBudgetInr: Long,
    val zeroBrokerageOnly: Boolean = false,
    val possessionTimeline: String,
    val specialRequirements: String,
    val summaryNote: String
)

data class FollowUpSuggestionResult(
    val recommendedNextStep: String,
    val suggestedFollowUpWhen: String,
    val draftMessages: List<String>
)

data class ExtractedListingDraft(
    val title: String,
    val category: PropertyCategory,
    val bhkType: BhkType = BhkType.NOT_APPLICABLE,
    val bathrooms: Int = 1,
    val roomSharingType: RoomSharingType = RoomSharingType.ENTIRE_HOME,
    val hasAc: Boolean = false,
    val hasKitchen: Boolean = false,
    val messageClass: ImportMessageClass = ImportMessageClass.PROPERTY_AVAILABLE,
    val extractionConfidence: Int = 80,
    val city: String,
    val locality: String,
    val address: String,
    val pinCode: String,
    val carpetAreaSqFt: Int,
    val builtUpAreaSqFt: Int,
    val monthlyRentInr: Long,
    val securityDepositInr: Long,
    val maintenanceInr: Long = 0L,
    val floorLabel: String,
    val furnishingStatus: FurnishingStatus,
    val amenitiesCsv: String,
    val brokerageTerms: String,
    val availabilityDate: String,
    val extractedContactHint: String,
    val missingFields: List<String>
)

data class ExtractedLeaseTerms(
    val landlordName: String,
    val tenantName: String,
    val monthlyRentInr: Long,
    val securityDepositInr: Long,
    val leaseStartDate: String,
    val leaseEndDate: String,
    val lockInPeriod: String,
    val noticePeriod: String,
    val escalationClause: String,
    val escalationQuote: String,
    val lockInQuote: String,
    val noticeQuote: String,
    val renewalDate: String,
    val renewalQuote: String,
    val maintenanceTerms: String,
    val maintenanceQuote: String,
    val suggestedReminderDate: String,
    val rawDocumentExcerpt: String
)

data class BrokerAssistantReply(
    val answerSummary: String,
    val actionableHighlights: List<String>,
    val referencedPropertyIds: List<String>,
    val referencedEnquiryIds: List<String>
)

data class AdminWhatsAppSourceMessage(
    val sourceIndex: Int,
    val senderName: String,
    val messageDate: String,
    val messageText: String
)

data class AdminAiExtractedListing(
    val sourceIndex: Int,
    val listingCode: String,
    val title: String,
    val purpose: String,
    val propertyType: String,
    val bhk: String,
    val priceInr: Long,
    val unsurePrice: Boolean,
    val depositInr: Long,
    val areaSqFt: Int,
    val furnishing: String,
    val floor: String,
    val locality: String,
    val city: String,
    val availableFrom: String,
    val description: String,
    val ownerName: String,
    val ownerPhone: String,
    val notes: String
)

data class AdminAiExtractedRequirement(
    val sourceIndex: Int,
    val seekerName: String,
    val seekerPhone: String,
    val purpose: String,
    val bhkPreference: String,
    val budgetInr: Long,
    val locality: String,
    val city: String,
    val summary: String
)

data class AdminAiBatchResult(
    val listings: List<AdminAiExtractedListing>,
    val requirements: List<AdminAiExtractedRequirement>
)

class VyaparAiRepository {

    private val strictFactSystemInstruction = content {
        text(
            "You are PropSetu's residential-first and commercial rental assistant for India. " +
                "Use plain, clear Indian English. " +
                "STRICT ACCURACY RULE: Never invent or fabricate property facts, BHK counts, square footage, " +
                "rents, deposits, metro/highway distances, RERA registration numbers, ownership, live availability, or amenities that were not provided in the input."
        )
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = strictFactSystemInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTextModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val requirementSchema = Schema.obj(
        properties = mapOf(
            "categoryName" to Schema.enumeration(
                values = PropertyCategory.entries.map { it.name },
                description = "Best matching PropertyCategory enum name (prefer RESIDENTIAL_* categories for homes/rooms/PG/hostels)"
            ),
            "bhkPreferenceName" to Schema.enumeration(
                values = BhkType.entries.map { it.name },
                description = "Preferred BHK configuration if mentioned, else NOT_APPLICABLE"
            ),
            "city" to Schema.string(description = "Indian city name, e.g. Bengaluru, Mumbai, Pune, New Delhi"),
            "preferredLocalities" to Schema.string(description = "Comma-separated localities mentioned or empty string"),
            "minAreaSqFt" to Schema.integer(description = "Minimum carpet area in sq.ft., default 450 for residential if unspecified"),
            "maxAreaSqFt" to Schema.integer(description = "Maximum carpet area in sq.ft., >= minAreaSqFt"),
            "minBudgetInr" to Schema.integer(description = "Minimum monthly rent in INR (integer rupees)"),
            "maxBudgetInr" to Schema.integer(description = "Maximum monthly rent in INR (integer rupees), >= minBudgetInr"),
            "zeroBrokerageOnly" to Schema.boolean(description = "True if user asks for zero brokerage / direct owner"),
            "possessionTimeline" to Schema.string(description = "e.g. Immediate, Within 15 Days, Within 30 Days"),
            "specialRequirements" to Schema.string(description = "Specific requirements mentioned by the user"),
            "summaryNote" to Schema.string(description = "1-sentence plain Indian English confirmation of what was understood")
        )
    )

    private fun createRequirementModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = strictFactSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = requirementSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryRequirementModel by lazy {
        createRequirementModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackRequirementModel by lazy {
        createRequirementModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val followUpSchema = Schema.obj(
        properties = mapOf(
            "recommendedNextStep" to Schema.string(description = "Clear action for the owner or broker to take next"),
            "suggestedFollowUpWhen" to Schema.string(description = "Suggested follow-up timing like Tomorrow 11 AM IST or In 2 Days"),
            "draftMessages" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 concise, polite Indian-English follow-up messages the owner/broker can review and send"
            )
        )
    )

    private fun createFollowUpModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = strictFactSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = followUpSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryFollowUpModel by lazy {
        createFollowUpModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackFollowUpModel by lazy {
        createFollowUpModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val extractionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Clear descriptive title using only facts present in the ad/image"),
            "categoryName" to Schema.enumeration(
                values = PropertyCategory.entries.map { it.name },
                description = "Best matching PropertyCategory enum name"
            ),
            "bhkTypeName" to Schema.enumeration(
                values = BhkType.entries.map { it.name },
                description = "BHK configuration if residential (1RK/1BHK/2BHK/3BHK/4BHK+), else NOT_APPLICABLE"
            ),
            "bathrooms" to Schema.integer(description = "Number of bathrooms if stated, else 1"),
            "roomSharingTypeName" to Schema.enumeration(
                values = RoomSharingType.entries.map { it.name },
                description = "Room sharing format: ENTIRE_HOME, PRIVATE_ROOM, TWIN_SHARING, or TRIPLE_SHARING"
            ),
            "hasAc" to Schema.boolean(description = "True if AC / Air Conditioning is explicitly mentioned"),
            "hasKitchen" to Schema.boolean(description = "True if kitchen / modular kitchen / cooking allowed is mentioned"),
            "messageClassName" to Schema.enumeration(
                values = ImportMessageClass.entries.map { it.name },
                description = "7-class classification: PROPERTY_AVAILABLE, TENANT_LOOKING, FLATMATE_WANTED, ROOM_AVAILABLE, PG_HOSTEL_LISTING, BROKER_INVENTORY, or IRRELEVANT"
            ),
            "extractionConfidence" to Schema.integer(description = "Confidence 0..100 based on how explicit the fields are in the source"),
            "city" to Schema.string(description = "Indian city name or empty string if absent"),
            "locality" to Schema.string(description = "Micro-market / locality or empty string if absent"),
            "address" to Schema.string(description = "Building / society / street address if stated, else empty string"),
            "pinCode" to Schema.string(description = "6-digit Indian PIN code if stated, else empty string"),
            "carpetAreaSqFt" to Schema.integer(description = "Carpet area in sq.ft., or 0 if not mentioned"),
            "builtUpAreaSqFt" to Schema.integer(description = "Built-up area in sq.ft., or 0 if not mentioned"),
            "monthlyRentInr" to Schema.integer(description = "Monthly rent in INR rupees (convert Lakh/K/Cr accurately), or 0 if not mentioned"),
            "securityDepositInr" to Schema.integer(description = "Security deposit in INR rupees, or 0 if not mentioned"),
            "maintenanceInr" to Schema.integer(description = "Monthly maintenance in INR rupees if stated, else 0"),
            "floorLabel" to Schema.string(description = "Floor stated (e.g. Ground Floor, 4th Floor), or empty string if absent"),
            "furnishingName" to Schema.enumeration(
                values = FurnishingStatus.entries.map { it.name },
                description = "Furnishing status if stated, else SEMI_FURNISHED"
            ),
            "amenitiesCsv" to Schema.string(description = "Comma-separated amenities explicitly stated, or empty string"),
            "brokerageTerms" to Schema.string(description = "Zero brokerage / side-by-side / 1-month terms if stated, else empty string"),
            "availabilityDate" to Schema.string(description = "Possession or move-in date if stated, else empty string"),
            "extractedContactHint" to Schema.string(description = "Contact name/hint if present for owner/admin verification, else empty string"),
            "missingFields" to Schema.array(
                items = Schema.string(),
                description = "List of essential listing fields missing from the source"
            )
        )
    )

    private fun createExtractionModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = strictFactSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = extractionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryExtractionModel by lazy {
        createExtractionModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackExtractionModel by lazy {
        createExtractionModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val leaseExtractionSchema = Schema.obj(
        properties = mapOf(
            "landlordName" to Schema.string(description = "Licensor / Landlord name if present, else empty string"),
            "tenantName" to Schema.string(description = "Licensee / Tenant / Lessee name if present, else empty string"),
            "monthlyRentInr" to Schema.integer(description = "Monthly rent / license fee in INR rupees (0 if unstated)"),
            "securityDepositInr" to Schema.integer(description = "Refundable security deposit in INR rupees (0 if unstated)"),
            "leaseStartDate" to Schema.string(description = "Commencement / start date if stated, else empty string"),
            "leaseEndDate" to Schema.string(description = "Expiry / end date if stated, else empty string"),
            "lockInPeriod" to Schema.string(description = "Lock-in duration e.g. '12 Months' or 'None', else empty string"),
            "noticePeriod" to Schema.string(description = "Termination notice period e.g. '2 Months', else empty string"),
            "escalationClause" to Schema.string(description = "Annual or periodic rent escalation terms e.g. '5% every 12 months', else empty string"),
            "escalationQuote" to Schema.string(description = "Verbatim quote or clause reference from document supporting escalationClause"),
            "lockInQuote" to Schema.string(description = "Verbatim quote or clause reference from document supporting lockInPeriod"),
            "noticeQuote" to Schema.string(description = "Verbatim quote or clause reference from document supporting noticePeriod"),
            "renewalDate" to Schema.string(description = "Renewal trigger / option notice date if stated, else empty string"),
            "renewalQuote" to Schema.string(description = "Verbatim quote or clause reference supporting renewalDate"),
            "maintenanceTerms" to Schema.string(description = "CAM / society maintenance & repair obligation summary, else empty string"),
            "maintenanceQuote" to Schema.string(description = "Verbatim quote or clause reference supporting maintenanceTerms"),
            "suggestedReminderDate" to Schema.string(description = "Recommended reminder date (e.g. '30 days before renewal: ...') or empty string"),
            "rawDocumentExcerpt" to Schema.string(description = "Key verbatim excerpt (under 600 chars) summarizing the agreement header and commercial schedule")
        )
    )

    private fun createLeaseModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = strictFactSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = leaseExtractionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryLeaseModel by lazy {
        createLeaseModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackLeaseModel by lazy {
        createLeaseModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val brokerAssistantSchema = Schema.obj(
        properties = mapOf(
            "answerSummary" to Schema.string(description = "Clear, concise Indian English answer grounded strictly in the authorized broker data provided"),
            "actionableHighlights" to Schema.array(
                items = Schema.string(),
                description = "Bullet-style concrete facts, dates, or next steps from the provided data (empty list if none)"
            ),
            "referencedPropertyIds" to Schema.array(
                items = Schema.string(),
                description = "Exact property IDs referenced from the provided data"
            ),
            "referencedEnquiryIds" to Schema.array(
                items = Schema.string(),
                description = "Exact enquiry IDs referenced from the provided data"
            )
        )
    )

    private fun createBrokerAssistantModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = strictFactSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = brokerAssistantSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryBrokerAssistantModel by lazy {
        createBrokerAssistantModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackBrokerAssistantModel by lazy {
        createBrokerAssistantModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val adminWhatsAppBatchSchema = Schema.obj(
        properties = mapOf(
            "listings" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sourceIndex" to Schema.integer(description = "0-based index of the input message"),
                        "listingCode" to Schema.string(description = "Listing code if explicitly present in message, else empty string"),
                        "title" to Schema.string(description = "Concise property title without phone numbers"),
                        "purpose" to Schema.enumeration(
                            values = listOf("rent", "sale"),
                            description = "rent for rental/lease/PG/flatmate, sale for purchase/resale/plot sale"
                        ),
                        "propertyType" to Schema.string(description = "Residential Flat, Independent House, Studio, PG / Hostel, Flatmate Share, Commercial Office, Retail Shop, Warehouse"),
                        "bhk" to Schema.string(description = "1RK, 1BHK, 2BHK, 3BHK, 4BHK+, or empty string if unstated"),
                        "priceInr" to Schema.integer(description = "Monthly rent (if rent) or total price (if sale) in INR rupees. Use 0 if missing or unit is ambiguous."),
                        "unsurePrice" to Schema.boolean(description = "True if price had an unclear unit (e.g. '45' without K/Lakh/Cr) or looks ambiguous"),
                        "depositInr" to Schema.integer(description = "Deposit in INR rupees, or 0 if not mentioned"),
                        "areaSqFt" to Schema.integer(description = "Carpet or built-up area in sq.ft., or 0 if not mentioned"),
                        "furnishing" to Schema.string(description = "Fully Furnished, Semi Furnished, Unfurnished, or empty string if unstated"),
                        "floor" to Schema.string(description = "Floor label if mentioned, else empty string"),
                        "locality" to Schema.string(description = "Area/sector/neighborhood if stated, else empty string"),
                        "city" to Schema.string(description = "City name if stated or clearly implied, else empty string"),
                        "availableFrom" to Schema.string(description = "Move-in / availability if stated, else empty string"),
                        "description" to Schema.string(description = "Clean public description using only facts from the message and NO phone numbers"),
                        "ownerName" to Schema.string(description = "Owner/broker contact name if stated or sender name if clearly the poster, else empty string"),
                        "ownerPhone" to Schema.string(description = "Phone number found in message, else empty string"),
                        "notes" to Schema.string(description = "Any private brokerage/internal notes from message, else empty string")
                    )
                ),
                description = "Available property listings extracted (1 item per flat; split multi-flat messages into separate items)"
            ),
            "requirements" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sourceIndex" to Schema.integer(description = "0-based index of the input message"),
                        "seekerName" to Schema.string(description = "Name of tenant/buyer/flatmate seeker if present"),
                        "seekerPhone" to Schema.string(description = "Phone number if present"),
                        "purpose" to Schema.string(description = "rent or sale"),
                        "bhkPreference" to Schema.string(description = "e.g. 2BHK, 1RK, Room, Office"),
                        "budgetInr" to Schema.integer(description = "Budget in INR rupees, or 0 if unstated"),
                        "locality" to Schema.string(description = "Preferred locality"),
                        "city" to Schema.string(description = "Preferred city"),
                        "summary" to Schema.string(description = "1-line requirement summary")
                    )
                ),
                description = "Tenant, buyer, or flatmate seeker requests (NOT available properties)"
            )
        )
    )

    private fun createAdminWhatsAppBatchModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = strictFactSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = adminWhatsAppBatchSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryAdminWhatsAppBatchModel by lazy {
        createAdminWhatsAppBatchModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackAdminWhatsAppBatchModel by lazy {
        createAdminWhatsAppBatchModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        allowQuotaFallback: Boolean = true,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isQuotaOrRateLimit = e is QuotaExceededException ||
                e.message.orEmpty().let { msg ->
                    val lower = msg.lowercase()
                    "429" in lower || "quota" in lower || "resource_exhausted" in lower || "rate limit" in lower
                }
            if (!allowQuotaFallback && isQuotaOrRateLimit) {
                throw e
            }
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generatePropertyDescriptionStream(
        title: String,
        category: PropertyCategory,
        city: String,
        locality: String,
        carpetAreaSqFt: Int,
        monthlyRentInr: Long,
        furnishingLabel: String,
        floorLabel: String,
        parkingSpaces: Int,
        possessionDate: String,
        amenities: String,
        extraSpecs: String,
        bhkType: BhkType = BhkType.NOT_APPLICABLE,
        bathrooms: Int = 1,
        hasAc: Boolean = false,
        hasKitchen: Boolean = true,
        occupancyType: OccupancyType = OccupancyType.ANY,
        onChunk: (String) -> Unit
    ): String {
        val prompt = buildString {
            appendLine("Write a concise, warm, trustworthy 2-paragraph Indian ${if (category.isResidential) "residential rental" else "commercial rental"} property description in simple Indian English using ONLY the facts below.")
            appendLine("Do NOT invent distances, nearby stations/IT parks, RERA numbers, or unmentioned amenities.")
            appendLine("Title: $title")
            appendLine("Property Type: ${category.label}")
            if (category.isResidential && bhkType != BhkType.NOT_APPLICABLE) {
                appendLine("Configuration: ${bhkType.label}, $bathrooms Bathroom(s)")
                appendLine("Kitchen: ${if (hasKitchen) "Available" else "Not included"} • AC: ${if (hasAc) "Yes" else "Not mentioned"}")
                appendLine("Preferred Residents: ${occupancyType.label}")
            }
            appendLine("Location: ${locality.ifBlank { "Central area" }}, $city")
            appendLine("Carpet Area: $carpetAreaSqFt sq.ft.")
            appendLine("Monthly Rent: ${IndiaFormatting.formatInr(monthlyRentInr)}")
            appendLine("Furnishing: $furnishingLabel")
            appendLine("Floor: $floorLabel")
            appendLine("Parking: $parkingSpaces spaces")
            appendLine("Possession / Move-in: $possessionDate")
            if (amenities.isNotBlank()) appendLine("Amenities provided: $amenities")
            if (extraSpecs.isNotBlank()) appendLine("Additional specs: $extraSpecs")
        }

        val fullText = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
        if (fullText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty property description.")
        }
        return fullText
    }

    suspend fun explainFlatmateCompatibility(
        seekerBrief: String,
        candidate: FlatmateListingEntity
    ): String {
        val prompt = buildString {
            appendLine("Write 2 concise, respectful bullet points in simple Indian English explaining how this flatmate post aligns with the user's preferences.")
            appendLine("Do NOT fabricate habits, personal background, or unstated amenities.")
            appendLine("Seeker preferences: ${seekerBrief.ifBlank { "Looking for a clean, well-located shared home within budget" }}")
            appendLine("Flatmate Post: ${candidate.title} (${candidate.listingIntent.label})")
            appendLine("Location: ${candidate.locality}, ${candidate.city}")
            appendLine("Config & Room: ${candidate.bhkConfiguration.label} • ${candidate.roomType.label} • ${candidate.furnishingStatus.label}")
            appendLine("Rent per person: ${IndiaFormatting.formatInr(candidate.rentPerPersonInr)}/mo, Deposit: ${IndiaFormatting.formatInr(candidate.depositPerPersonInr)}")
            appendLine("Occupancy preference: ${candidate.occupancyType.label} • Move-in: ${candidate.moveInDate}")
            appendLine("Lifestyle & house rules: ${candidate.lifestylePreferences}; ${candidate.houseRules}")
        }
        return runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().trim()
        }.ifBlank { "Compatible location, budget, and house sharing format based on listed preferences." }
    }

    suspend fun interpretRequirement(naturalQuery: String, defaultCity: String): InterpretedRequirement {
        val prompt = buildString {
            appendLine("Extract structured Indian residential or commercial property search parameters from this request.")
            appendLine("Support 1RK/1BHK/2BHK/3BHK/4BHK flats, independent houses, studios, single/shared rooms, PGs, hostels, co-living, and commercial properties.")
            appendLine("Convert 'L' or 'Lakh' to INR (e.g. 1.5 Lakh = 150000), 'K' to thousands (25K = 25000), 'Cr' to 10000000.")
            appendLine("If city is not mentioned, default to '$defaultCity'. Do not fabricate unrelated constraints.")
            appendLine("User request: $naturalQuery")
        }

        val jsonString = runWithFallback(primaryRequirementModel, fallbackRequirementModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val catRaw = json.optString("categoryName", PropertyCategory.RESIDENTIAL_FLAT.name)
        val category = safeEnumValue(catRaw, PropertyCategory.RESIDENTIAL_FLAT)
        val bhkPref = safeEnumValue(json.optString("bhkPreferenceName", BhkType.NOT_APPLICABLE.name), BhkType.NOT_APPLICABLE)
        val minArea = json.optInt("minAreaSqFt", if (category.isResidential) 400 else 800).coerceAtLeast(80)
        val maxArea = json.optInt("maxAreaSqFt", (minArea * 1.5).toInt()).coerceAtLeast(minArea)
        val minBudget = json.optLong("minBudgetInr", if (category.isResidential) 8_000L else 50_000L).coerceAtLeast(2_000L)
        val maxBudget = json.optLong("maxBudgetInr", minBudget.coerceAtLeast(if (category.isResidential) 45_000L else 150_000L)).coerceAtLeast(minBudget)

        return InterpretedRequirement(
            category = category,
            bhkPreference = bhkPref,
            city = json.optString("city", defaultCity).ifBlank { defaultCity },
            preferredLocalities = json.optString("preferredLocalities", ""),
            minAreaSqFt = minArea,
            maxAreaSqFt = maxArea,
            minBudgetInr = minBudget,
            maxBudgetInr = maxBudget,
            zeroBrokerageOnly = json.optBoolean("zeroBrokerageOnly", false),
            possessionTimeline = json.optString("possessionTimeline", "Immediate").ifBlank { "Immediate" },
            specialRequirements = json.optString("specialRequirements", ""),
            summaryNote = json.optString("summaryNote", "Search preference understood. Review fields before saving.")
        )
    }

    suspend fun suggestEnquiryFollowUps(
        enquiry: EnquiryEntity,
        property: PropertyEntity?
    ): FollowUpSuggestionResult {
        val prompt = buildString {
            appendLine("Suggest practical follow-up steps and 2–3 short Indian-English messages for a broker managing this commercial property enquiry.")
            appendLine("Never invent property specs or discounts not listed here.")
            appendLine("Property: ${enquiry.propertyTitle} in ${enquiry.propertyCity}")
            if (property != null) {
                appendLine("Rent: ${IndiaFormatting.formatInrCompact(property.monthlyRentInr)}/mo, Area: ${property.carpetAreaSqFt} sq.ft., Brokerage: ${property.brokerageTerms}")
            }
            appendLine("Prospect: ${enquiry.tenantName} (${enquiry.businessName})")
            appendLine("Current Stage: ${enquiry.stage.label}")
            appendLine("Enquiry Message: ${enquiry.message}")
            if (enquiry.followUpDate.isNotBlank()) {
                appendLine("Existing Follow-up Date: ${enquiry.followUpDate}")
            }
        }

        val jsonString = runWithFallback(primaryFollowUpModel, fallbackFollowUpModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val arr = json.optJSONArray("draftMessages")
        val drafts = if (arr != null) {
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
        } else emptyList()

        return FollowUpSuggestionResult(
            recommendedNextStep = json.optString("recommendedNextStep", "Call the prospect to confirm budget and preferred site visit slot."),
            suggestedFollowUpWhen = json.optString("suggestedFollowUpWhen", "Tomorrow 11:00 AM IST"),
            draftMessages = drafts
        )
    }

    suspend fun extractListingFromText(
        rawAdvertisement: String,
        defaultCity: String,
        allowQuotaFallback: Boolean = true
    ): ExtractedListingDraft {
        val prompt = buildString {
            appendLine("Classify and extract residential or commercial rental property advertisement fields from the text below.")
            appendLine("Classify messageClassName into one of the 7 classes: PROPERTY_AVAILABLE, TENANT_LOOKING, FLATMATE_WANTED, ROOM_AVAILABLE, PG_HOSTEL_LISTING, BROKER_INVENTORY, IRRELEVANT.")
            appendLine("The text may be in English, Hindi ('फ्लैट', 'कमरा', 'किराया', 'पीजी', 'दुकान', 'गोदाम', 'जमा'), or Hinglish ('2BHK flat HSR Layout 28k rent 1L deposit', 'flatmate chahiye').")
            appendLine("Extract BHK configuration (1RK/1BHK/2BHK/3BHK/4BHK+), bathrooms, maintenance, AC, kitchen, room sharing format, deposit, rent, and zero-brokerage terms.")
            appendLine("Convert Indian currency shorthand accurately (e.g. '1.5L' or '1.5 लाख' = 150000, '28K' = 28000, '1.2 Cr' = 12000000).")
            appendLine("If any field is missing, return 0 for numbers, false for unstated booleans, or empty string for text, and list missing essentials in missingFields.")
            appendLine("If city is omitted, leave city blank unless clearly implied (hint default city: $defaultCity). NEVER fabricate values.")
            appendLine("Advertisement:")
            appendLine(rawAdvertisement.take(4000))
        }

        val jsonString = runWithFallback(
            primary = primaryExtractionModel,
            fallback = fallbackExtractionModel,
            allowQuotaFallback = allowQuotaFallback
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseExtractedJson(jsonString, rawAdvertisement)
    }

    suspend fun extractListingFromImage(
        bitmap: Bitmap,
        sourceLabel: String,
        defaultCity: String
    ): ExtractedListingDraft {
        val scaledBitmap = scaleBitmapUnderLimit(bitmap, maxDim = 1280)
        val prompt = content {
            image(scaledBitmap)
            text(
                "Inspect this authorized residential or commercial property photograph or brochure ($sourceLabel). " +
                    "Read English, Hindi, or Hinglish text visible on signboards, flyers, or rate cards. " +
                    "Extract ONLY clearly visible facts (category, BHK config, room format, location/title text, " +
                    "area, rent, deposit, maintenance, floor, furnishing, AC/kitchen/amenities, brokerage terms). " +
                    "IMPORTANT: Never assume an image proves ownership, mandate authorization, or live availability. " +
                    "Leave unmentioned numeric fields as 0 and unmentioned text as empty string, and list missing fields. " +
                    "Hint default city if needed only when clearly shown: $defaultCity."
            )
        }

        val jsonString = runWithFallback(primaryExtractionModel, fallbackExtractionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseExtractedJson(jsonString, sourceLabel)
    }

    suspend fun extractLeaseFromText(
        rawLeaseText: String,
        documentName: String
    ): ExtractedLeaseTerms {
        val prompt = buildString {
            appendLine("Extract commercial lease / leave-and-license terms from the agreement text below ($documentName).")
            appendLine("For EVERY extracted clause (escalation, lock-in, notice, renewal, maintenance), you MUST include a verbatim quote or clause number reference from the document in the corresponding *Quote field.")
            appendLine("If a term is absent from the text, return empty string (or 0 for numbers). NEVER invent legal clauses, percentages, or dates.")
            appendLine("Document Text:")
            appendLine(rawLeaseText.take(16000))
        }
        val jsonString = runWithFallback(primaryLeaseModel, fallbackLeaseModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseExtractedLeaseJson(jsonString)
    }

    suspend fun extractLeaseFromPdfBytes(
        pdfBytes: ByteArray,
        documentName: String
    ): ExtractedLeaseTerms {
        val prompt = content {
            inlineData(pdfBytes, "application/pdf")
            text(
                "Inspect this commercial lease / leave-and-license PDF ($documentName). " +
                    "Extract commercial terms, rent escalation, lock-in period, notice period, renewal date, and maintenance obligations. " +
                    "Include a verbatim quote or clause/section reference from the PDF for every extracted clause in the *Quote fields. " +
                    "If a clause is not present, return empty string or 0. Never invent legal obligations."
            )
        }
        val jsonString = runWithFallback(primaryLeaseModel, fallbackLeaseModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseExtractedLeaseJson(jsonString)
    }

    suspend fun extractLeaseFromImages(
        bitmaps: List<Bitmap>,
        documentName: String
    ): ExtractedLeaseTerms {
        val scaled = bitmaps.take(5).map { scaleBitmapUnderLimit(it, maxDim = 1280) }
        val prompt = content {
            scaled.forEach { bmp -> image(bmp) }
            text(
                "Inspect these authorized pages of a lease / leave-and-license agreement ($documentName). " +
                    "Extract landlord/tenant names, monthly rent, security deposit, start/end dates, lock-in, notice, escalation, renewal, and maintenance terms. " +
                    "Include verbatim quotes / page clause references in the *Quote fields. Leave absent fields blank or 0."
            )
        }
        val jsonString = runWithFallback(primaryLeaseModel, fallbackLeaseModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        return parseExtractedLeaseJson(jsonString)
    }

    suspend fun answerBrokerQuestion(
        question: String,
        authorizedContext: String
    ): BrokerAssistantReply {
        val prompt = buildString {
            appendLine("You are the Broker Business Assistant for PropSetu.")
            appendLine("Answer the broker's question using ONLY the authorized live workspace data below.")
            appendLine("If matching records do not exist in the data below, state that honestly — NEVER fabricate enquiries, properties, visits, or tenant names.")
            appendLine("Include exact matching property IDs and enquiry IDs in referencedPropertyIds / referencedEnquiryIds when relevant.")
            appendLine()
            appendLine("Authorized Broker Data:")
            appendLine(authorizedContext.take(16000))
            appendLine()
            appendLine("Broker Question: $question")
        }
        val jsonString = runWithFallback(primaryBrokerAssistantModel, fallbackBrokerAssistantModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("Assistant returned an empty response.")
        }
        val json = JSONObject(jsonString)
        fun readArray(key: String): List<String> {
            val arr = json.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }
        return BrokerAssistantReply(
            answerSummary = json.optString("answerSummary", "").ifBlank { "Here is what I found in your workspace." },
            actionableHighlights = readArray("actionableHighlights"),
            referencedPropertyIds = readArray("referencedPropertyIds"),
            referencedEnquiryIds = readArray("referencedEnquiryIds")
        )
    }

    suspend fun extractAdminWhatsAppBatch(
        messages: List<AdminWhatsAppSourceMessage>
    ): AdminAiBatchResult {
        if (messages.isEmpty()) return AdminAiBatchResult(emptyList(), emptyList())
        val prompt = buildString {
            appendLine("Parse these Indian WhatsApp real-estate group messages (English, Hindi, or Hinglish).")
            appendLine("Rules:")
            appendLine("1. Skip system lines, greetings ('Good morning', 'Happy Diwali', emojis), and <Media omitted> chatter.")
            appendLine("2. If one message lists multiple flats/properties, emit SEPARATE objects in 'listings' (1 object per flat) sharing the same sourceIndex.")
            appendLine("3. Put tenant, buyer, or flatmate seeker posts ('looking for', 'need 2bhk', 'flatmate chahiye') in 'requirements', NEVER in 'listings'.")
            appendLine("4. Convert prices carefully: '15k'/'15K' -> 15000, '45 lakh'/'45L' -> 4500000, '1.2 cr' -> 12000000. If unit is unclear/ambiguous, set priceInr = 0 and unsurePrice = true.")
            appendLine("5. NEVER guess missing fields: leave blank string \"\" or 0 if not present in the message.")
            appendLine("6. Keep public title and description free of phone numbers; put phone numbers ONLY in ownerPhone / seekerPhone.")
            appendLine()
            messages.forEach { msg ->
                appendLine("--- MESSAGE sourceIndex=${msg.sourceIndex} ---")
                if (msg.senderName.isNotBlank()) appendLine("Sender: ${msg.senderName}")
                if (msg.messageDate.isNotBlank()) appendLine("Date: ${msg.messageDate}")
                appendLine(msg.messageText.take(2500))
                appendLine()
            }
        }

        val jsonString = runWithFallback(primaryAdminWhatsAppBatchModel, fallbackAdminWhatsAppBatchModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty WhatsApp extraction batch.")
        }
        val root = JSONObject(jsonString)
        val listings = buildList {
            val arr = root.optJSONArray("listings")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val rawPurpose = obj.optString("purpose", "rent").trim().lowercase()
                    add(
                        AdminAiExtractedListing(
                            sourceIndex = obj.optInt("sourceIndex", 0),
                            listingCode = obj.optString("listingCode", "").trim(),
                            title = obj.optString("title", "").trim(),
                            purpose = if (rawPurpose == "sale") "sale" else "rent",
                            propertyType = obj.optString("propertyType", "").trim(),
                            bhk = obj.optString("bhk", "").trim(),
                            priceInr = obj.optLong("priceInr", 0L).coerceAtLeast(0L),
                            unsurePrice = obj.optBoolean("unsurePrice", false),
                            depositInr = obj.optLong("depositInr", 0L).coerceAtLeast(0L),
                            areaSqFt = obj.optInt("areaSqFt", 0).coerceAtLeast(0),
                            furnishing = obj.optString("furnishing", "").trim(),
                            floor = obj.optString("floor", "").trim(),
                            locality = obj.optString("locality", "").trim(),
                            city = obj.optString("city", "").trim(),
                            availableFrom = obj.optString("availableFrom", "").trim(),
                            description = obj.optString("description", "").trim(),
                            ownerName = obj.optString("ownerName", "").trim(),
                            ownerPhone = obj.optString("ownerPhone", "").trim(),
                            notes = obj.optString("notes", "").trim()
                        )
                    )
                }
            }
        }
        val requirements = buildList {
            val arr = root.optJSONArray("requirements")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        AdminAiExtractedRequirement(
                            sourceIndex = obj.optInt("sourceIndex", 0),
                            seekerName = obj.optString("seekerName", "").trim(),
                            seekerPhone = obj.optString("seekerPhone", "").trim(),
                            purpose = obj.optString("purpose", "rent").trim().lowercase(),
                            bhkPreference = obj.optString("bhkPreference", "").trim(),
                            budgetInr = obj.optLong("budgetInr", 0L).coerceAtLeast(0L),
                            locality = obj.optString("locality", "").trim(),
                            city = obj.optString("city", "").trim(),
                            summary = obj.optString("summary", "").trim()
                        )
                    )
                }
            }
        }
        return AdminAiBatchResult(listings = listings, requirements = requirements)
    }

    private fun scaleBitmapUnderLimit(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(bitmap, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
    }

    private fun parseExtractedJson(jsonString: String, rawSource: String = ""): ExtractedListingDraft {
        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty extraction result.")
        }
        val json = JSONObject(jsonString)
        val missingArr = json.optJSONArray("missingFields")
        val missing = if (missingArr != null) {
            (0 until missingArr.length()).mapNotNull { i -> missingArr.optString(i).takeIf { it.isNotBlank() } }
        } else emptyList()
        val rawContact = json.optString("extractedContactHint", "").trim()
        val redactedContact = ImportParserAndValidator.redactPhoneHints(rawContact).ifBlank {
            ImportParserAndValidator.redactPhoneHints(rawSource).ifBlank { rawContact }
        }

        return ExtractedListingDraft(
            title = json.optString("title", "").trim(),
            category = safeEnumValue(json.optString("categoryName", PropertyCategory.RESIDENTIAL_FLAT.name), PropertyCategory.RESIDENTIAL_FLAT),
            bhkType = safeEnumValue(json.optString("bhkTypeName", BhkType.NOT_APPLICABLE.name), BhkType.NOT_APPLICABLE),
            bathrooms = json.optInt("bathrooms", 1).coerceIn(0, 20),
            roomSharingType = safeEnumValue(json.optString("roomSharingTypeName", RoomSharingType.ENTIRE_HOME.name), RoomSharingType.ENTIRE_HOME),
            hasAc = json.optBoolean("hasAc", false),
            hasKitchen = json.optBoolean("hasKitchen", false),
            messageClass = safeEnumValue(
                json.optString("messageClassName", ImportMessageClass.PROPERTY_AVAILABLE.name),
                ImportMessageClass.PROPERTY_AVAILABLE
            ),
            extractionConfidence = json.optInt("extractionConfidence", 80).coerceIn(0, 100),
            city = json.optString("city", "").trim(),
            locality = json.optString("locality", "").trim(),
            address = json.optString("address", "").trim(),
            pinCode = json.optString("pinCode", "").filter(Char::isDigit).take(6),
            carpetAreaSqFt = json.optInt("carpetAreaSqFt", 0).coerceAtLeast(0),
            builtUpAreaSqFt = json.optInt("builtUpAreaSqFt", 0).coerceAtLeast(0),
            monthlyRentInr = json.optLong("monthlyRentInr", 0L).coerceAtLeast(0L),
            securityDepositInr = json.optLong("securityDepositInr", 0L).coerceAtLeast(0L),
            maintenanceInr = json.optLong("maintenanceInr", 0L).coerceAtLeast(0L),
            floorLabel = json.optString("floorLabel", "").trim(),
            furnishingStatus = safeEnumValue(json.optString("furnishingName", FurnishingStatus.SEMI_FURNISHED.name), FurnishingStatus.SEMI_FURNISHED),
            amenitiesCsv = json.optString("amenitiesCsv", "").trim(),
            brokerageTerms = json.optString("brokerageTerms", "").trim(),
            availabilityDate = json.optString("availabilityDate", "").trim(),
            extractedContactHint = redactedContact,
            missingFields = missing
        )
    }

    private fun parseExtractedLeaseJson(jsonString: String): ExtractedLeaseTerms {
        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty lease extraction result.")
        }
        val json = JSONObject(jsonString)
        return ExtractedLeaseTerms(
            landlordName = json.optString("landlordName", "").trim(),
            tenantName = json.optString("tenantName", "").trim(),
            monthlyRentInr = json.optLong("monthlyRentInr", 0L).coerceAtLeast(0L),
            securityDepositInr = json.optLong("securityDepositInr", 0L).coerceAtLeast(0L),
            leaseStartDate = json.optString("leaseStartDate", "").trim(),
            leaseEndDate = json.optString("leaseEndDate", "").trim(),
            lockInPeriod = json.optString("lockInPeriod", "").trim(),
            noticePeriod = json.optString("noticePeriod", "").trim(),
            escalationClause = json.optString("escalationClause", "").trim(),
            escalationQuote = json.optString("escalationQuote", "").trim(),
            lockInQuote = json.optString("lockInQuote", "").trim(),
            noticeQuote = json.optString("noticeQuote", "").trim(),
            renewalDate = json.optString("renewalDate", "").trim(),
            renewalQuote = json.optString("renewalQuote", "").trim(),
            maintenanceTerms = json.optString("maintenanceTerms", "").trim(),
            maintenanceQuote = json.optString("maintenanceQuote", "").trim(),
            suggestedReminderDate = json.optString("suggestedReminderDate", "").trim(),
            rawDocumentExcerpt = json.optString("rawDocumentExcerpt", "").trim()
        )
    }
}

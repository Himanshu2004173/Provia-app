package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.BusinessAccent
import com.example.ui.theme.BusinessContainer
import com.example.ui.theme.FarmerAccent
import com.example.ui.theme.FarmerContainer
import com.example.ui.theme.StudentAccent
import com.example.ui.theme.StudentContainer
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class Profession(
    val displayName: String,
    val tagline: String,
    val description: String,
    val accentColor: Color,
    val containerColor: Color,
    @DrawableRes val coverDrawable: Int,
    val subcategories: List<String>,
    val starterCommunities: List<CommunityTemplate>,
    val trendingTopics: List<String>,
) {
    STUDENT(
        displayName = "Student",
        tagline = "Study smarter together",
        description = "An isolated network exclusively for students to share notes, exam tips, reels, and peer study groups.",
        accentColor = StudentAccent,
        containerColor = StudentContainer,
        coverDrawable = R.drawable.img_student_cover_1798460171769,
        subcategories = listOf(
            "Class 12 PCB",
            "Class 12 PCM",
            "Class 10 Board Prep",
            "Engineering / B.Tech",
            "Medical / NEET",
            "JEE Preparation",
            "Commerce & CA",
            "Arts & Humanities",
            "Undergraduate / College",
            "Competitive Exams",
        ),
        starterCommunities = listOf(
            CommunityTemplate("Class 12 PCB", "Daily biology diagrams, physics derivations, and organic chemistry revision.", "Board Exams"),
            CommunityTemplate("Board Exam Preparation", "Sample papers, time management schedules, and peer Q&A before exams.", "Academics"),
            CommunityTemplate("NEET & JEE Study Circle", "Mock test discussions, formula sheets, and doubt solving.", "Entrance Exams"),
        ),
        trendingTopics = listOf("#BoardExam2027", "#Class12PCB", "#StudyNotes", "#NEETPrep", "#QuickRevision", "#CodingClub"),
    ),
    BUSINESS(
        displayName = "Business",
        tagline = "Build, partner & scale",
        description = "A private network strictly for founders, operators, MSMEs, and business leaders to exchange insights.",
        accentColor = BusinessAccent,
        containerColor = BusinessContainer,
        coverDrawable = R.drawable.img_business_cover_1798460174059,
        subcategories = listOf(
            "Startup Founder",
            "Small Business Owner",
            "Retail & Wholesale",
            "Manufacturing & MSME",
            "E-commerce & D2C",
            "Finance & Accounting",
            "Marketing & Sales",
            "Consulting & Strategy",
            "Logistics & Supply Chain",
            "Hospitality & Food",
        ),
        starterCommunities = listOf(
            CommunityTemplate("Startup Community", "Pitch decks, GTM playbooks, hiring tips, and founder peer feedback.", "Startups"),
            CommunityTemplate("Small Business Owners", "Cash flow management, local marketing, and vendor networking.", "MSME"),
            CommunityTemplate("D2C & E-Commerce Hub", "Conversion optimization, fulfillment logistics, and digital growth.", "Growth"),
        ),
        trendingTopics = listOf("#MSMEGrowth", "#StartupIndia", "#CashFlowTips", "#RetailOps", "#VendorNetwork", "#BrandBuilding"),
    ),
    FARMER(
        displayName = "Farmer",
        tagline = "Grow better yields",
        description = "A dedicated network exclusively for farmers to share crop advice, soil health, mandi prices, and modern practices.",
        accentColor = FarmerAccent,
        containerColor = FarmerContainer,
        coverDrawable = R.drawable.img_farmer_cover_1798460175343,
        subcategories = listOf(
            "Grain & Wheat Farming",
            "Organic Farming",
            "Horticulture & Fruits",
            "Vegetable Cultivation",
            "Dairy & Livestock",
            "Pulses & Oilseeds",
            "Floriculture",
            "Agri-Tech & Drip Irrigation",
            "Poultry & Fisheries",
            "Seed Production",
        ),
        starterCommunities = listOf(
            CommunityTemplate("Jalaun Farmers", "Regional crop advisories, weather alerts, and local mandi rate discussions.", "Regional"),
            CommunityTemplate("Organic Farming", "Natural fertilizers, vermicomposting, and chemical-free pest management.", "Sustainable"),
            CommunityTemplate("Smart Irrigation Circle", "Drip systems, solar pumps, and water conservation strategies.", "Agri-Tech"),
        ),
        trendingTopics = listOf("#OrganicFarming", "#JalaunFarmers", "#SoilHealth", "#MandiRates", "#DripIrrigation", "#RabiSeason"),
    );

    companion object {
        fun fromRaw(raw: String?): Profession? =
            entries.firstOrNull { it.name == raw }
    }
}

data class CommunityTemplate(
    val name: String,
    val description: String,
    val category: String,
)

enum class PostType(val label: String) {
    TEXT("Post"),
    PHOTO("Photo"),
    VIDEO("Video"),
    REEL("Reel"),
    DOCUMENT("PDF / Doc"),
    POLL("Poll"),
    QUESTION("Question");

    companion object {
        fun fromRaw(raw: String?): PostType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class ConversationStatus {
    REQUESTED,
    ACCEPTED,
    DECLINED;

    companion object {
        fun fromRaw(raw: String?): ConversationStatus =
            entries.firstOrNull { it.name == raw } ?: REQUESTED
    }
}

enum class MessageType {
    TEXT,
    PHOTO,
    DOCUMENT;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class NotificationType(val label: String) {
    LIKE("Like"),
    COMMENT("Comment"),
    FOLLOW("New Follower"),
    MESSAGE_REQUEST("Message Request"),
    COMMUNITY_INVITE("Community Invite"),
    MENTION("Mention");

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: MENTION
    }
}

enum class FeedTab(val label: String) {
    FOR_YOU("For You"),
    FOLLOWING("Following"),
    REELS("Reels"),
    LATEST("Latest"),
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val mobileNumber: String = "",
    val profession: String = "",
    val subcategory: String = "",
    val bio: String = "",
    val location: String = "",
    val onboardingCompleted: Boolean = false,
    val phoneVerified: Boolean = false,
    val publicProfile: Boolean = true,
    val allowMessageRequests: Boolean = true,
    val showLocation: Boolean = true,
    val spamProtection: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val professionEnum: Profession?
        get() = Profession.fromRaw(profession)
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val profession: String = "",
    val fullName: String = "",
    val subcategory: String = "",
    val bio: String = "",
    val location: String = "",
    val skills: List<String> = emptyList(),
    val interests: List<String> = emptyList(),
    val achievements: List<String> = emptyList(),
    val avatarKey: String = "",
    val coverKey: String = "",
    val publicProfile: Boolean = true,
    val showLocation: Boolean = true,
    val allowMessageRequests: Boolean = true,
    val verified: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorSubcategory: String = "",
    val profession: String = "",
    val postType: String = PostType.TEXT.name,
    val content: String = "",
    val mediaLabel: String = "",
    val documentName: String = "",
    val location: String = "",
    val communityId: String = "",
    val communityName: String = "",
    val pollOptions: List<String> = emptyList(),
    val pollVotes: List<Long> = emptyList(),
    val tags: List<String> = emptyList(),
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val postTypeEnum: PostType
        get() = PostType.fromRaw(postType)
}

@Keep
@IgnoreExtraProperties
data class Comment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorSubcategory: String = "",
    val profession: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Community(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "",
    val location: String = "",
    val profession: String = "",
    val membersCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val requesterId: String = "",
    val requesterName: String = "",
    val receiverId: String = "",
    val receiverName: String = "",
    val profession: String = "",
    val status: String = ConversationStatus.REQUESTED.name,
    val starredBy: List<String> = emptyList(),
    val lastMessage: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: ConversationStatus
        get() = ConversationStatus.fromRaw(status)

    fun otherParticipantId(currentUserId: String): String =
        if (requesterId == currentUserId) receiverId else requesterId

    fun otherParticipantName(currentUserId: String): String =
        if (requesterId == currentUserId) receiverName else requesterName
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantIds: List<String> = emptyList(),
    val profession: String = "",
    val messageType: String = MessageType.TEXT.name,
    val text: String = "",
    val attachmentName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val messageTypeEnum: MessageType
        get() = MessageType.fromRaw(messageType)
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val profession: String = "",
    val type: String = NotificationType.MENTION.name,
    val message: String = "",
    val targetId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val typeEnum: NotificationType
        get() = NotificationType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val blockedName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedPostRef(
    @DocumentId val id: String = "",
    val postId: String = "",
    val profession: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowEdge(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetId: String = "",
    val profession: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class RoadmapModule(
    val title: String,
    val subtitle: String,
    val version: String,
)

val FutureModules = listOf(
    RoadmapModule("Learning Hub", "Structured courses & curated study paths", "Coming Soon"),
    RoadmapModule("AI Assistant", "Context-aware study, business & crop guide", "Planned"),
    RoadmapModule("Live Classes & Webinars", "Interactive mentor-led sessions", "Planned"),
    RoadmapModule("Events", "Local meetups, workshops & agri-fairs", "Planned"),
    RoadmapModule("Marketplace", "Trusted peer-to-peer services & supplies", "Planned"),
    RoadmapModule("Jobs & Internships", "Role-specific opportunities & referrals", "Planned"),
    RoadmapModule("Professional Verification", "Verified badges for educators, MSMEs & growers", "Planned"),
)

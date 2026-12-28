package com.example.pawpoint.util;

import com.example.pawpoint.model.Comment;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Post;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Stage 8: pure-Java rules for the text-only community.
 * Categories and pet tags are fixed; three reports hide a post; saved posts stay local.
 */
public final class CommunityRules {

    public static final String CATEGORY_ADVICE = "Advice";
    public static final String CATEGORY_QUESTIONS = "Questions";
    public static final String CATEGORY_EXPERIENCES = "Experiences";
    public static final String CATEGORY_ADOPTION = "Adoption stories";

    public static final String[] CATEGORIES = {
            CATEGORY_ADVICE, CATEGORY_QUESTIONS, CATEGORY_EXPERIENCES, CATEGORY_ADOPTION
    };

    public static final String PET_GENERAL = "General";

    public static final String[] PET_TYPES = {
            PET_GENERAL, Pet.TYPE_DOG, Pet.TYPE_CAT, Pet.TYPE_BIRD, Pet.TYPE_RABBIT,
            Pet.TYPE_OTHER
    };

    public static final int MAX_USERNAME = 40;
    public static final int MAX_TEXT = 1000;
    public static final int MAX_CITY = 80;
    public static final int MAX_REPORT_REASON = 500;
    public static final int REPORTS_TO_HIDE = 3;
    public static final String DEFAULT_USERNAME = "Pet friend";

    private CommunityRules() {
    }

    /** The public name shown on posts and comments. Email addresses are never used. */
    public static String username(String rawName) {
        String cleaned = rawName == null ? "" : rawName.trim().replaceAll("\\s+", " ");
        if (cleaned.isEmpty()) {
            return DEFAULT_USERNAME;
        }
        if (cleaned.length() > MAX_USERNAME) {
            cleaned = cleaned.substring(0, MAX_USERNAME).trim();
        }
        return cleaned.isEmpty() ? DEFAULT_USERNAME : cleaned;
    }

    public static boolean isValidCategory(String category) {
        if (category == null) {
            return false;
        }
        String trimmed = category.trim();
        for (String allowed : CATEGORIES) {
            if (allowed.equals(trimmed)) {
                return true;
            }
        }
        return false;
    }

    public static String normalizeCategory(String category) {
        if (category != null) {
            String trimmed = category.trim();
            for (String allowed : CATEGORIES) {
                if (allowed.equalsIgnoreCase(trimmed)) {
                    return allowed;
                }
            }
        }
        return CATEGORIES[0];
    }

    public static boolean isValidPetType(String petType) {
        if (petType == null) {
            return false;
        }
        String trimmed = petType.trim();
        for (String allowed : PET_TYPES) {
            if (allowed.equals(trimmed)) {
                return true;
            }
        }
        return false;
    }

    public static String normalizePetType(String petType) {
        if (petType != null) {
            String trimmed = petType.trim();
            for (String allowed : PET_TYPES) {
                if (allowed.equalsIgnoreCase(trimmed)) {
                    return allowed;
                }
            }
        }
        return PET_GENERAL;
    }

    public static boolean isValidCity(String city) {
        return CityCoords.normalize(city) != null;
    }

    public static boolean isValidPostText(String text) {
        return PriceBoardRules.isValidText(text, MAX_TEXT);
    }

    public static boolean isValidCommentText(String text) {
        return PriceBoardRules.isValidText(text, MAX_TEXT);
    }

    public static boolean isValidPostDraft(String category, String petType, String city,
                                           String text) {
        return isValidCategory(category)
                && isValidPetType(petType)
                && isValidCity(city)
                && isValidPostText(text);
    }

    public static boolean isValidReportReason(String reason) {
        return PriceBoardRules.isValidText(reason, MAX_REPORT_REASON);
    }

    /** Shape check for a post read from Firestore; invalid rows are skipped safely. */
    public static boolean isDisplayablePost(Post post) {
        if (post == null) {
            return false;
        }
        return !post.getAuthorUid().trim().isEmpty()
                && PriceBoardRules.isValidText(post.getUsername(), MAX_USERNAME)
                && PriceBoardRules.isValidText(post.getText(), MAX_TEXT)
                && isValidCategory(post.getCategory())
                && isValidPetType(post.getPetType())
                && PriceBoardRules.isValidText(post.getCity(), MAX_CITY)
                && post.getLikeCount() >= 0
                && post.getReportCount() >= 0
                && post.getCreatedAt() > 0;
    }

    public static boolean isHiddenAfterReports(int reportCount) {
        return reportCount >= REPORTS_TO_HIDE;
    }

    public static boolean canDeleteComment(Comment comment, String currentUid) {
        return comment != null && currentUid != null && !currentUid.isEmpty()
                && currentUid.equals(comment.getAuthorUid());
    }

    public static boolean canReportPost(Post post, String currentUid) {
        return post != null && currentUid != null && !currentUid.isEmpty()
                && !post.isOwnedBy(currentUid) && !post.isHidden();
    }

    /** Only the author can delete their own post, even after it is hidden. */
    public static boolean canDeletePost(Post post, String currentUid) {
        return post != null && currentUid != null && !currentUid.isEmpty()
                && post.isOwnedBy(currentUid);
    }

    /** Hidden posts stay read-only for review, so the author can only edit a visible post. */
    public static boolean canEditPost(Post post, String currentUid) {
        return canDeletePost(post, currentUid) && !post.isHidden();
    }

    /** Filters the loaded visible posts and returns the newest matching post first. */
    public static List<Post> filterAndSort(List<Post> posts, String category, String petType,
                                           String city, boolean savedOnly,
                                           Set<String> savedIds) {
        List<Post> result = new ArrayList<>();
        if (posts == null) {
            return result;
        }
        String cat = category == null ? "" : category.trim();
        String pet = petType == null ? "" : petType.trim();
        String place = city == null ? "" : city.trim();
        for (Post post : posts) {
            if (post == null || post.isHidden()) {
                continue;
            }
            if (!cat.isEmpty() && !cat.equals(post.getCategory())) {
                continue;
            }
            if (!pet.isEmpty() && !pet.equals(post.getPetType())) {
                continue;
            }
            if (!place.isEmpty() && !place.equalsIgnoreCase(post.getCity())) {
                continue;
            }
            if (savedOnly && (savedIds == null || !savedIds.contains(post.getId()))) {
                continue;
            }
            result.add(post);
        }
        Collections.sort(result, new Comparator<Post>() {
            @Override
            public int compare(Post a, Post b) {
                int byDate = Long.compare(b.getCreatedAt(), a.getCreatedAt());
                if (byDate != 0) {
                    return byDate;
                }
                return a.getId().compareTo(b.getId());
            }
        });
        return result;
    }
}

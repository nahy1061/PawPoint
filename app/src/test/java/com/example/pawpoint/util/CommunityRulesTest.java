package com.example.pawpoint.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.pawpoint.model.Comment;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Post;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Unit tests for community validation, three-report hiding and feed filters. */
public class CommunityRulesTest {

    private static Post post(String id, String category, String petType, String city,
                             long createdAt, boolean hidden) {
        Post p = new Post();
        p.setId(id);
        p.setAuthorUid("author-" + id);
        p.setUsername("Alex");
        p.setText("A useful post about " + id);
        p.setCategory(category);
        p.setPetType(petType);
        p.setCity(city);
        p.setCreatedAt(createdAt);
        p.setHidden(hidden);
        return p;
    }

    @Test
    public void usernameIsCleanedBoundedAndHasFallback() {
        assertEquals("Pet friend", CommunityRules.username(null));
        assertEquals("Pet friend", CommunityRules.username("   "));
        assertEquals("Ayesha Khan", CommunityRules.username("  Ayesha   Khan "));
        StringBuilder longName = new StringBuilder();
        for (int i = 0; i < 60; i++) {
            longName.append('a');
        }
        String cleaned = CommunityRules.username(longName.toString());
        assertEquals(CommunityRules.MAX_USERNAME, cleaned.length());
    }

    @Test
    public void categoriesAndPetTypesAreFixed() {
        assertTrue(CommunityRules.isValidCategory("Adoption stories"));
        assertFalse(CommunityRules.isValidCategory("Selling"));
        assertEquals("Adoption stories",
                CommunityRules.normalizeCategory("adoption stories"));
        assertEquals("Advice", CommunityRules.normalizeCategory("unknown"));

        assertTrue(CommunityRules.isValidPetType("General"));
        assertTrue(CommunityRules.isValidPetType(Pet.TYPE_CAT));
        assertFalse(CommunityRules.isValidPetType("Dragon"));
        assertEquals(Pet.TYPE_DOG, CommunityRules.normalizePetType("dog"));
        assertEquals("General", CommunityRules.normalizePetType("dragon"));
    }

    @Test
    public void postDraftNeedsValidCategoryPetCityAndText() {
        String text = "My first week with a rescue cat.";
        assertTrue(CommunityRules.isValidPostDraft(
                "Experiences", Pet.TYPE_CAT, "Lahore", text));
        assertFalse(CommunityRules.isValidPostDraft(
                "For sale", Pet.TYPE_CAT, "Lahore", text));
        assertFalse(CommunityRules.isValidPostDraft(
                "Experiences", "Dragon", "Lahore", text));
        assertFalse(CommunityRules.isValidPostDraft(
                "Experiences", Pet.TYPE_CAT, "Atlantis", text));
        assertFalse(CommunityRules.isValidPostDraft(
                "Experiences", Pet.TYPE_CAT, "Lahore", "   "));
    }

    @Test
    public void textLimitsAcceptBoundaryAndRejectOverflow() {
        StringBuilder max = new StringBuilder();
        StringBuilder tooLong = new StringBuilder();
        for (int i = 0; i < CommunityRules.MAX_TEXT; i++) {
            max.append('a');
        }
        tooLong.append(max).append('b');
        assertTrue(CommunityRules.isValidPostText(max.toString()));
        assertTrue(CommunityRules.isValidCommentText(max.toString()));
        assertFalse(CommunityRules.isValidPostText(tooLong.toString()));
        assertFalse(CommunityRules.isValidCommentText(tooLong.toString()));
        assertFalse(CommunityRules.isValidCommentText(null));
    }

    @Test
    public void reportReasonsAreBounded() {
        assertTrue(CommunityRules.isValidReportReason("Spam"));
        assertFalse(CommunityRules.isValidReportReason(" "));
        StringBuilder longReason = new StringBuilder();
        for (int i = 0; i < 501; i++) {
            longReason.append('r');
        }
        assertFalse(CommunityRules.isValidReportReason(longReason.toString()));
    }

    @Test
    public void postIsHiddenAtThreeReports() {
        assertFalse(CommunityRules.isHiddenAfterReports(0));
        assertFalse(CommunityRules.isHiddenAfterReports(2));
        assertTrue(CommunityRules.isHiddenAfterReports(3));
        assertTrue(CommunityRules.isHiddenAfterReports(4));
    }

    @Test
    public void onlyTheAuthorCanDeleteAComment() {
        Comment comment = new Comment();
        comment.setAuthorUid("user-a");
        assertTrue(CommunityRules.canDeleteComment(comment, "user-a"));
        assertFalse(CommunityRules.canDeleteComment(comment, "user-b"));
        assertFalse(CommunityRules.canDeleteComment(comment, ""));
        assertFalse(CommunityRules.canDeleteComment(null, "user-a"));
    }

    @Test
    public void onlyTheAuthorCanEditOrDeleteAPost() {
        Post visible = post("p1", "Advice", Pet.TYPE_DOG, "Lahore", 100, false);
        visible.setAuthorUid("owner");
        assertTrue(CommunityRules.canEditPost(visible, "owner"));
        assertTrue(CommunityRules.canDeletePost(visible, "owner"));
        assertFalse(CommunityRules.canEditPost(visible, "reader"));
        assertFalse(CommunityRules.canDeletePost(visible, "reader"));
        assertFalse(CommunityRules.canEditPost(visible, ""));
        assertFalse(CommunityRules.canDeletePost(visible, null));
        assertFalse(CommunityRules.canEditPost(null, "owner"));
        assertFalse(CommunityRules.canDeletePost(null, "owner"));

        visible.setHidden(true);
        assertFalse(CommunityRules.canEditPost(visible, "owner"));
        assertTrue(CommunityRules.canDeletePost(visible, "owner"));
    }

    @Test
    public void ownOrHiddenPostsCannotBeReported() {
        Post post = post("p1", "Advice", Pet.TYPE_DOG, "Lahore", 100, false);
        post.setAuthorUid("owner");
        assertTrue(CommunityRules.canReportPost(post, "reader"));
        assertFalse(CommunityRules.canReportPost(post, "owner"));
        post.setHidden(true);
        assertFalse(CommunityRules.canReportPost(post, "reader"));
        assertFalse(CommunityRules.canReportPost(post, ""));
    }

    @Test
    public void feedFiltersCategoryPetCitySavedAndHidesReportedPosts() {
        Post dogAdvice = post("a", "Advice", Pet.TYPE_DOG, "Lahore", 100, false);
        Post catQuestion = post("b", "Questions", Pet.TYPE_CAT, "Karachi", 300, false);
        Post dogStory = post("c", "Adoption stories", Pet.TYPE_DOG, "Lahore", 200, false);
        Post hidden = post("d", "Advice", Pet.TYPE_DOG, "Lahore", 400, true);
        List<Post> all = Arrays.asList(dogAdvice, catQuestion, dogStory, hidden);

        List<Post> newest = CommunityRules.filterAndSort(all, "", "", "", false, null);
        assertEquals(3, newest.size());
        assertEquals("b", newest.get(0).getId());
        assertEquals("c", newest.get(1).getId());
        assertEquals("a", newest.get(2).getId());

        assertEquals(1, CommunityRules.filterAndSort(all, "Advice", "", "", false, null).size());
        assertEquals(1, CommunityRules.filterAndSort(
                all, "", Pet.TYPE_CAT, "", false, null).size());
        assertEquals(2, CommunityRules.filterAndSort(
                all, "", "", "Lahore", false, null).size());
        assertEquals(2, CommunityRules.filterAndSort(
                all, "", Pet.TYPE_DOG, "Lahore", false, null).size());

        Set<String> saved = new HashSet<>(Arrays.asList("a", "d"));
        List<Post> savedRows = CommunityRules.filterAndSort(
                all, "", "", "", true, saved);
        assertEquals(1, savedRows.size());
        assertEquals("a", savedRows.get(0).getId());
    }
}

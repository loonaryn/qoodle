package com.qoodle.android.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Comprehensive Moodle Web Services surface (mirrors what regular Moodle / the official Moodle app can do).
 * Everything here goes through MoodleApi.call; anything not wrapped can be invoked via [MoodleApi.call]
 * (the in-app "Raw API" screen exposes the same). Server must have the `moodle_mobile_app` service
 * (or equivalent) enabled and the function authorised for the token.
 */
@Suppress("unused")
object MoodleWs {

    // ----------------------------------------------------------- Site / auth
    suspend fun siteInfo(api: MoodleApi) = api.siteInfo()
    suspend fun checkUpdates(api: MoodleApi, courseid: Long, toCheck: List<Pair<String, String>> = emptyList()): JSONObject =
        api.callObject("core_course_check_updates", listOf("courseid" to courseid.toString()))
    suspend fun getPublicConfig(api: MoodleApi): JSONObject = api.callObject("core_webservice_get_site_info")
    suspend fun mobileConfig(api: MoodleApi): JSONObject =
        try { api.callObject("tool_mobile_get_config") } catch (e: Exception) { JSONObject() }
    suspend fun getAutologinKey(api: MoodleApi): JSONObject? = api.autologinKey()
    suspend fun getPublicKey(api: MoodleApi): JSONObject =
        try { api.callObject("tool_mobile_get_public_key") } catch (e: Exception) { JSONObject() }

    // ----------------------------------------------------------- Courses
    suspend fun getCourse(api: MoodleApi, id: Long): JSONArray =
        api.callArray("core_course_get_courses", listOf("options[ids][0]" to id.toString()))
    suspend fun getCourses(api: MoodleApi): JSONArray = api.callArray("core_course_get_courses")
    suspend fun getCoursesByField(api: MoodleApi, field: String, value: String): JSONObject =
        api.callObject("core_course_get_courses_by_field", listOf("field" to field, "value" to value))
    suspend fun getCategories(api: MoodleApi, parent: Long = 0): JSONArray =
        api.callArray("core_course_get_categories", listOf("criteria[0][key]" to "parent", "criteria[0][value]" to parent.toString()))
    suspend fun searchCourses(api: MoodleApi, q: String): JSONObject = api.searchCourses(q)
    suspend fun getEnrolledCoursesByTimeline(api: MoodleApi, classification: String): List<Course> =
        api.enrolledCoursesByClassification(classification)
    suspend fun getUserCourses(api: MoodleApi, userid: Long): List<Course> = api.usersCourses(userid)
    suspend fun getCourseContents(api: MoodleApi, courseid: Long): List<CourseSection> = api.courseContents(courseid)
    suspend fun setFavouriteCourse(api: MoodleApi, courseid: Long, favourite: Boolean): JSONArray =
        api.callArray("core_user_set_user_preferences", listOf(
            "preferences[0][type]" to "favourite_course_$courseid", "preferences[0][value]" to if (favourite) "1" else "0"))
    suspend fun viewCourse(api: MoodleApi, courseid: Long): Boolean =
        try { api.call("core_course_view_course", listOf("courseid" to courseid.toString())); true } catch (e: Exception) { false }

    // ----------------------------------------------------------- Completion
    suspend fun activitiesCompletionStatus(api: MoodleApi, courseid: Long, userid: Long): JSONObject =
        api.activitiesCompletion(courseid, userid)
    suspend fun updateActivityCompletion(api: MoodleApi, cmid: Long, completed: Boolean): Boolean =
        api.updateActivityCompletion(cmid, completed)
    suspend fun courseCompletionStatus(api: MoodleApi, courseid: Long, userid: Long): JSONObject =
        api.courseCompletion(courseid, userid)
    suspend fun getCourseModule(api: MoodleApi, cmid: Long): JSONObject =
        api.callObject("core_course_get_course_module", listOf("cmid" to cmid.toString()))

    // ----------------------------------------------------------- Grades
    suspend fun gradeItems(api: MoodleApi, courseid: Long, userid: Long): JSONObject = api.gradeItems(courseid, userid)
    suspend fun gradesTable(api: MoodleApi, courseid: Long, userid: Long): JSONObject = api.gradesTable(courseid, userid)
    suspend fun overviewGrades(api: MoodleApi, userid: Long): JSONArray = api.overviewGrades(userid)
    suspend fun getGrades(api: MoodleApi, courseid: Long, userids: List<Long> = emptyList()): JSONObject {
        val p = mutableListOf("courseid" to courseid.toString())
        userids.forEachIndexed { i, id -> p.add("userids[$i]" to id.toString()) }
        return api.callObject("core_grades_get_grades", p)
    }
    suspend fun graderReport(api: MoodleApi, courseid: Long, groupid: Long = 0, page: Int = 0, perPage: Int = 50): JSONObject =
        api.callObject("gradereport_grader_get_grade_items", listOf("courseid" to courseid.toString(), "groupid" to groupid.toString(), "page" to page.toString(), "perpage" to perPage.toString()))

    // ----------------------------------------------------------- Assignments
    suspend fun assignments(api: MoodleApi, courseid: Long): JSONObject = api.assignments(courseid)
    suspend fun assignSubmissionStatus(api: MoodleApi, assignid: Long, userid: Long = 0): JSONObject = api.assignmentSubmissionStatus(assignid, userid)
    suspend fun assignSaveSubmission(api: MoodleApi, assignid: Long, text: String? = null, itemid: Long? = null): JSONObject = api.assignSaveSubmission(assignid, text, itemid)
    suspend fun assignSubmitForGrading(api: MoodleApi, assignid: Long): JSONObject = api.assignSubmitForGrading(assignid)
    suspend fun assignRemoveSubmission(api: MoodleApi, assignid: Long): JSONObject = api.callObject("mod_assign_remove_submission", listOf("assignid" to assignid.toString()))
    suspend fun assignSaveGrade(api: MoodleApi, assignid: Long, userid: Long, grade: Double, feedbackText: String = ""): JSONObject =
        api.callObject("mod_assign_save_grade", listOf(
            "assignid" to assignid.toString(), "userid" to userid.toString(), "grade" to grade.toString(),
            "feedbacktext" to feedbackText, "feedbackformat" to "1", "addattempt" to "0"))
    suspend fun assignGetGrades(api: MoodleApi, assignmentids: List<Long>): JSONObject {
        val p = mutableListOf<Pair<String, String>>(); assignmentids.forEachIndexed { i, id -> p.add("assignmentids[$i]" to id.toString()) }
        return api.callObject("mod_assign_get_grades", p)
    }
    suspend fun assignListParticipants(api: MoodleApi, assignid: Long): JSONArray =
        api.callArray("mod_assign_list_participants", listOf("assignid" to assignid.toString()))

    // ----------------------------------------------------------- Quiz
    suspend fun quizzes(api: MoodleApi, courseid: Long): JSONObject = api.quizzes(courseid)
    suspend fun quizAccessInfo(api: MoodleApi, quizid: Long): JSONObject = api.quizAccessInformation(quizid)
    suspend fun quizUserAttempts(api: MoodleApi, quizid: Long, userid: Long): JSONObject = api.quizUserAttempts(quizid, userid)
    suspend fun quizStartAttempt(api: MoodleApi, quizid: Long): JSONObject = api.quizStartAttempt(quizid)
    suspend fun quizAttemptData(api: MoodleApi, attemptid: Long, page: Int = -1): JSONObject = api.quizAttemptData(attemptid, page)
    suspend fun quizSaveAttempt(api: MoodleApi, attemptid: Long, data: List<Pair<String, String>>): JSONObject = api.quizSaveAttempt(attemptid, data)
    suspend fun quizProcessAttempt(api: MoodleApi, attemptid: Long, data: List<Pair<String, String>>, finish: Boolean = true): JSONObject = api.quizProcessAttempt(attemptid, data, finish)
    suspend fun quizAttemptReview(api: MoodleApi, attemptid: Long): JSONObject = api.quizAttemptReview(attemptid)
    suspend fun quizAttemptSummary(api: MoodleApi, attemptid: Long): JSONObject = api.callObject("mod_quiz_get_attempt_summary", listOf("attemptid" to attemptid.toString()))
    suspend fun quizUserBestGrade(api: MoodleApi, quizid: Long, userid: Long): JSONObject = api.quizUserBestGrade(quizid, userid)
    suspend fun quizReviewOptions(api: MoodleApi, quizid: Long): JSONObject = api.callObject("mod_quiz_get_quiz_review_options", listOf("quizid" to quizid.toString()))

    // ----------------------------------------------------------- Forum
    suspend fun forums(api: MoodleApi, courseid: Long): JSONArray = api.forums(courseid)
    suspend fun forumDiscussions(api: MoodleApi, forumid: Long, page: Int = 0): JSONObject = api.forumDiscussions(forumid, page)
    suspend fun forumDiscussion(api: MoodleApi, discussionid: Long): JSONObject = api.callObject("mod_forum_get_discussion", listOf("discussionid" to discussionid.toString()))
    suspend fun discussionPosts(api: MoodleApi, discussionid: Long): JSONObject = api.discussionPosts(discussionid)
    suspend fun forumAddDiscussion(api: MoodleApi, forumid: Long, subject: String, message: String): JSONObject = api.forumAddDiscussion(forumid, subject, message)
    suspend fun forumAddPost(api: MoodleApi, postid: Long, subject: String, message: String): JSONObject = api.forumAddPost(postid, subject, message)
    suspend fun forumCanAddDiscussion(api: MoodleApi, forumid: Long): JSONObject = api.callObject("mod_forum_can_add_discussion", listOf("forumid" to forumid.toString()))
    suspend fun forumSetSubscription(api: MoodleApi, forumid: Long, subscribed: Boolean): Boolean =
        try { api.call("mod_forum_set_subscription_state", listOf("forumid" to forumid.toString(), "subscribed" to if (subscribed) "1" else "0")); true } catch (e: Exception) { false }

    // ----------------------------------------------------------- Calendar
    suspend fun actionEventsByTimesort(api: MoodleApi, limitnum: Int = 50, timesortfrom: Long = 0): JSONObject = api.actionEventsByTimesort(limitnum, timesortfrom)
    suspend fun actionEventsByCourses(api: MoodleApi, courseids: List<Long>, timesortfrom: Long = 0, timesortto: Long = 0): JSONObject {
        val p = mutableListOf("timesortfrom" to timesortfrom.toString(), "timesortto" to timesortto.toString())
        courseids.forEachIndexed { i, id -> p.add("courseids[$i]" to id.toString()) }
        return api.callObject("core_calendar_get_action_events_by_courses", p)
    }
    suspend fun calendarEvents(api: MoodleApi, timestart: Long, timeend: Long, courseids: List<Long> = emptyList()): JSONObject = api.calendarEvents(courseids, timestart, timeend)
    suspend fun calendarMonthlyView(api: MoodleApi, year: Int, month: Int, courseid: Long = 0): JSONObject =
        api.callObject("core_calendar_get_calendar_monthly_view", listOf("year" to year.toString(), "month" to month.toString(), "courseid" to courseid.toString()))
    suspend fun createCalendarEvents(api: MoodleApi, name: String, timestart: Long, description: String = "", courseid: Long = 0): JSONObject =
        api.callObject("core_calendar_create_calendar_events", listOf(
            "events[0][name]" to name, "events[0][timestart]" to timestart.toString(),
            "events[0][description]" to description, "events[0][eventtype]" to if (courseid > 0) "course" else "user",
            "events[0][courseid]" to courseid.toString(), "events[0][format]" to "1"))
    suspend fun deleteCalendarEvents(api: MoodleApi, eventids: List<Long>): JSONObject {
        val p = mutableListOf<Pair<String, String>>(); eventids.forEachIndexed { i, id -> p.add("events[$i][eventid]" to id.toString()); p.add("events[$i][repeat]" to "0") }
        return api.callObject("core_calendar_delete_calendar_events", p)
    }

    // ----------------------------------------------------------- Messaging
    suspend fun conversations(api: MoodleApi, userid: Long): JSONObject = api.conversations(userid)
    suspend fun conversation(api: MoodleApi, userid: Long, conversationid: Long): JSONObject =
        api.callObject("core_message_get_conversation", listOf("userid" to userid.toString(), "conversationid" to conversationid.toString()))
    suspend fun conversationMessages(api: MoodleApi, userid: Long, conversationid: Long): JSONObject = api.conversationMessages(userid, conversationid)
    suspend fun sendInstantMessage(api: MoodleApi, touserid: Long, text: String): JSONArray = api.sendInstantMessage(touserid, text)
    suspend fun sendMessagesToConversation(api: MoodleApi, conversationid: Long, text: String): JSONArray =
        api.callArray("core_message_send_messages_to_conversation", listOf("conversationid" to conversationid.toString(), "messages[0][text]" to text))
    suspend fun unreadCount(api: MoodleApi, userid: Long): Int = api.unreadConversationsCount(userid)
    suspend fun markConversationRead(api: MoodleApi, userid: Long, conversationid: Long): Boolean = api.markAllMessagesRead(userid, conversationid)
    suspend fun contacts(api: MoodleApi, userid: Long): JSONObject = api.callObject("core_message_get_contacts", listOf("userid" to userid.toString()))
    suspend fun searchContacts(api: MoodleApi, query: String, userid: Long = 0): JSONArray =
        api.callArray("core_message_search_contacts", listOf("searchtext" to query, "userid" to userid.toString()))
    suspend fun blockUser(api: MoodleApi, userid: Long, blockeduserid: Long): Boolean =
        try { api.call("core_message_block_user", listOf("userid" to userid.toString(), "blockeduserid" to blockeduserid.toString())); true } catch (e: Exception) { false }
    suspend fun getConversationMembers(api: MoodleApi, userid: Long, conversationid: Long): JSONArray =
        api.callArray("core_message_get_conversation_members", listOf("userid" to userid.toString(), "conversationid" to conversationid.toString()))

    // ----------------------------------------------------------- Notifications
    suspend fun notifications(api: MoodleApi, userid: Long): JSONObject = api.notifications(userid)
    suspend fun markNotificationRead(api: MoodleApi, id: Long): Boolean = api.markNotificationRead(id)
    suspend fun markAllNotificationsRead(api: MoodleApi, userid: Long): Boolean = api.markAllNotificationsRead(userid)
    suspend fun notificationPreferences(api: MoodleApi, userid: Long): JSONObject =
        try { api.callObject("core_notification_get_user_notification_preferences", listOf("userid" to userid.toString())) } catch (e: Exception) { JSONObject() }

    // ----------------------------------------------------------- User
    suspend fun usersByField(api: MoodleApi, field: String, value: String): JSONArray = api.userByField(field, value)
    suspend fun courseUserProfiles(api: MoodleApi, courseid: Long, userids: List<Long>): JSONArray = api.courseUserProfiles(courseid, userids)
    suspend fun enrolledUsers(api: MoodleApi, courseid: Long): JSONArray = api.enrolledUsers(courseid)
    suspend fun userPreferences(api: MoodleApi, userid: Long, name: String = ""): JSONObject = api.userPreferences(userid, name)
    suspend fun setUserPreferences(api: MoodleApi, prefs: List<Pair<String, String>>): JSONArray {
        val p = mutableListOf<Pair<String, String>>(); prefs.forEachIndexed { i, (k, v) -> p.add("preferences[$i][type]" to k); p.add("preferences[$i][value]" to v) }
        return api.callArray("core_user_set_user_preferences", p)
    }
    suspend fun updateUser(api: MoodleApi, userid: Long, field: String, value: String): JSONObject =
        api.callObject("core_user_update_users", listOf("users[0][id]" to userid.toString(), "users[0][$field]" to value))
    suspend fun participantDetails(api: MoodleApi, userids: List<Long>): JSONArray {
        val p = mutableListOf("field" to "id")
        userids.forEachIndexed { i, id -> p.add("values[$i]" to id.toString()) }
        return api.callArray("core_user_get_users_by_field", p)
    }

    // ----------------------------------------------------------- Badges / competencies
    suspend fun userBadges(api: MoodleApi, userid: Long): JSONObject = api.userBadges(userid)
    suspend fun badge(api: MoodleApi, badgeid: Long, userid: Long = 0): JSONObject = api.callObject("core_badges_get_badge", listOf("badgeid" to badgeid.toString(), "userid" to userid.toString()))
    suspend fun courseCompetencies(api: MoodleApi, courseid: Long): JSONArray = api.competencyListCourse(courseid)
    suspend fun userLearningPlans(api: MoodleApi, userid: Long): JSONArray =
        try { api.callArray("core_competency_get_user_plans", listOf("userid" to userid.toString())) } catch (e: Exception) { JSONArray() }

    // ----------------------------------------------------------- Files / modules
    suspend fun fileUrlWithToken(api: MoodleApi, fileurl: String): String = api.fileUrlWithToken(fileurl)
    suspend fun downloadFile(api: MoodleApi, fileurl: String): ByteArray = api.downloadFile(fileurl)
    suspend fun modPage(api: MoodleApi, courseid: Long): JSONObject = api.modPages(courseid)
    suspend fun modResource(api: MoodleApi, courseid: Long): JSONObject = api.modResources(courseid)
    suspend fun modBook(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_book_get_books_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modFolder(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_folder_get_folders_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modUrl(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_url_get_urls_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modLabel(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_label_get_labels_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modGlossary(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_glossary_get_glossaries_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modLesson(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_lesson_get_lessons_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modWiki(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_wiki_get_wikis_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modChoice(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_choice_get_choices_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modFeedback(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_feedback_get_feedbacks_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modSurvey(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_survey_get_surveys_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modWorkshop(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_workshop_get_workshops_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modData(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_data_get_databases_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modChat(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_chat_get_chats_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modScorm(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_scorm_get_scorms_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modLti(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_lti_get_ltis_by_courses", listOf("courseids[0]" to courseid.toString()))
    suspend fun modH5p(api: MoodleApi, courseid: Long): JSONObject = api.callObject("mod_h5pactivity_get_h5pactivities_by_courses", listOf("courseids[0]" to courseid.toString()))

    // ----------------------------------------------------------- Search
    suspend fun searchGlobal(api: MoodleApi, q: String, page: Int = 0): JSONObject =
        api.callObject("core_search_get_results", listOf("query" to q, "page" to page.toString()))
    suspend fun searchUsers(api: MoodleApi, q: String): JSONObject =
        api.callObject("core_search_get_results", listOf("query" to q, "search" to "user"))

    // ----------------------------------------------------------- Enrolment
    suspend fun selfEnrol(api: MoodleApi, courseid: Long, password: String = ""): JSONObject =
        api.callObject("enrol_self_enrol_user", listOf("courseid" to courseid.toString(), "password" to password))
    suspend fun guestEnrol(api: MoodleApi, courseid: Long): JSONObject =
        api.callObject("enrol_guest_enrol_user", listOf("courseid" to courseid.toString()))
    suspend fun userEnrolments(api: MoodleApi, userid: Long): JSONArray =
        api.callArray("core_enrol_get_users_courses", listOf("userid" to userid.toString()))

    // ----------------------------------------------------------- Notes / comments / tags / ratings
    suspend fun getNotes(api: MoodleApi, userid: Long, courseid: Long = 0): JSONArray =
        api.callArray("core_notes_get_notes", listOf("userid" to userid.toString(), "courseid" to courseid.toString()))
    suspend fun createNote(api: MoodleApi, userid: Long, courseid: Long, text: String, type: String = "personal"): JSONObject =
        api.callObject("core_notes_create_notes", listOf(
            "notes[0][userid]" to userid.toString(), "notes[0][courseid]" to courseid.toString(),
            "notes[0][text]" to text, "notes[0][publishstate]" to type, "notes[0][format]" to "1"))
    suspend fun getComments(api: MoodleApi, contextlevel: String, instanceid: Long, component: String, itemid: Long): JSONArray =
        api.callArray("core_comment_get_comments", listOf("contextlevel" to contextlevel, "instanceid" to instanceid.toString(), "component" to component, "itemid" to itemid.toString()))
    suspend fun userTags(api: MoodleApi, userid: Long): JSONArray =
        try { api.callArray("core_tag_get_tags", listOf("userid" to userid.toString())) } catch (e: Exception) { JSONArray() }
    suspend fun getRatings(api: MoodleApi, contextlevel: String, instanceid: Long, component: String, ratingarea: String, itemid: Long): JSONArray =
        api.callArray("core_rating_get_item_ratings", listOf("contextlevel" to contextlevel, "instanceid" to instanceid.toString(), "component" to component, "ratingarea" to ratingarea, "itemid" to itemid.toString()))
}

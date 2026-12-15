package com.example.kidoquest.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.kidoquest.auth.LoginScreenPreview
import com.example.kidoquest.auth.RegisterScreenPreview
import com.example.kidoquest.home.HomeScreenPreview
import com.example.kidoquest.library.LibraryScreenPreview
import com.example.kidoquest.profile.ProfileEditScreenPreview
import com.example.kidoquest.profile.ProfileHomeScreenPreview
import com.example.kidoquest.profile.ProfileSettingsPreview
import com.example.kidoquest.profile.ProfileHelpPreview
import com.example.kidoquest.story.CreateStoryScreenPreview
import com.example.kidoquest.story.PilotStoryLoadingPreview
import com.example.kidoquest.story.PilotStoryRetryPreview
import com.example.kidoquest.story.PilotStoryScreenPreview
import com.example.kidoquest.story.SavedJourneyScreenPreview
import com.example.kidoquest.story.WhyQuestionSheetPreview

// Open this file in Android Studio to see the app screens together.
@Preview(name = "Đăng nhập", group = "Tài khoản", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun LoginScreen() = LoginScreenPreview()

@Preview(name = "Đăng ký", group = "Tài khoản", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun RegisterScreen() = RegisterScreenPreview()

@Preview(name = "Chỉnh sửa hồ sơ", group = "Tài khoản", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun ProfileScreen() = ProfileEditScreenPreview()

@Preview(name = "Hồ sơ chính", group = "Tài khoản", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun ProfileHomeScreen() = ProfileHomeScreenPreview()

@Preview(name = "Cài đặt hồ sơ", group = "Tài khoản", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun ProfileSettings() = ProfileSettingsPreview()

@Preview(name = "Trợ giúp và hỗ trợ", group = "Tài khoản", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun ProfileHelp() = ProfileHelpPreview()

@Preview(name = "Trang chủ", group = "Khám phá", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun HomeScreen() = HomeScreenPreview()

@Preview(name = "Thư viện", group = "Khám phá", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun LibraryScreen() = LibraryScreenPreview()

@Preview(name = "Thiết lập hành trình", group = "Truyện", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun CreateStoryScreen() = CreateStoryScreenPreview()

@Preview(name = "Cảnh truyện", group = "Truyện", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun PilotStoryScreen() = PilotStoryScreenPreview()

@Preview(name = "Đang tạo cảnh", group = "Truyện", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun PilotStoryLoading() = PilotStoryLoadingPreview()

@Preview(name = "Lỗi giọng đọc", group = "Truyện", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun PilotStoryRetry() = PilotStoryRetryPreview()

@Preview(name = "Hành trình đã lưu", group = "Truyện", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun SavedJourneyScreen() = SavedJourneyScreenPreview()

@Preview(name = "Hỏi Vì sao?", group = "Truyện", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun WhyQuestionSheet(): Unit = WhyQuestionSheetPreview()

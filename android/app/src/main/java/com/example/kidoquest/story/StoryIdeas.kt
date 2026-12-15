package com.example.kidoquest.story

import com.example.kidoquest.R

data class StoryIdea(
    val id: String, val title: String, val premise: String, val themeId: String, val goalId: String,
    val coverRes: Int,
)

object StoryIdeas {
    val all = listOf(
        StoryIdea("forest_glow_seed", "Hạt sáng dưới tán cây", "Một bạn thú bị lạc cần lần theo những hạt sáng để về nhà trước khi trời tối.", "forest", "help", R.drawable.cover_squirrel_adventure),
        StoryIdea("forest_rainbow_seed", "Cầu vồng sau cơn mưa", "Các bạn lần theo dấu màu để tìm nơi tổ chức hội khu rừng.", "forest", "sharing", R.drawable.cover_turtle_journey),
        StoryIdea("forest_missing_map", "Tấm bản đồ bị nhòe", "Một cơn mưa làm nhòe bản đồ; cả nhóm cần thành thật và tìm đường thay thế.", "forest", "honesty", R.drawable.cover_turtle_journey),
        StoryIdea("fantasy_cloud_post", "Bưu điện trên mây", "Một lá thư cần được chuyển qua những hòn đảo mây và các cư dân kỳ lạ.", "fantasy", "help", R.drawable.cover_candy_kingdom),
        StoryIdea("fantasy_moon_garden", "Khu vườn trăng non", "Những bông hoa phép thuật nở khi các bạn lắng nghe và chia sẻ.", "fantasy", "sharing", R.drawable.cover_candy_kingdom),
        StoryIdea("galaxy_rover", "Xe thám hiểm tí hon", "Một xe thám hiểm bị lạc gần trạm không gian; nhóm bạn phối hợp và nhờ phi hành gia.", "galaxy", "ask_help", R.drawable.topic_space),
        StoryIdea("galaxy_star_signal", "Tín hiệu từ ngôi sao xanh", "Phi hành đoàn giải mã tín hiệu từ hành tinh thân thiện bằng quan sát an toàn.", "galaxy", "help", R.drawable.topic_space),
        StoryIdea("fantasy_dragon_promise", "Lời hứa với rồng con", "Nhân vật làm thất lạc món đồ của rồng con và cần thành thật để cùng khắc phục.", "fantasy", "honesty", R.drawable.cover_candy_kingdom),
    )
    fun byId(id: String?) = all.firstOrNull { it.id == id }
}

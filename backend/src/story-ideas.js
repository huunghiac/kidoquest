// Curated seeds for AI generated stories. These are premises, not fixed scenes.
export const storyIdeas = [
  { id: 'forest_glow_seed', title: 'Hạt sáng dưới tán cây', premise: 'Nhân vật tìm thấy những hạt sáng nhỏ đang dẫn một bạn thú lạc đường về nhà trước khi trời tối.', themeId: 'forest', goalId: 'help' },
  { id: 'forest_rainbow_seed', title: 'Cầu vồng sau cơn mưa', premise: 'Sau cơn mưa, nhân vật cùng bạn bè lần theo những dấu màu để tìm nơi tổ chức hội khu rừng.', themeId: 'forest', goalId: 'sharing' },
  { id: 'forest_missing_map', title: 'Tấm bản đồ bị nhòe', premise: 'Một tấm bản đồ bị nước mưa làm nhòe; nhân vật cần kể thật điều đã xảy ra và cùng mọi người tìm đường thay thế.', themeId: 'forest', goalId: 'honesty' },
  { id: 'fantasy_cloud_post', title: 'Bưu điện trên mây', premise: 'Nhân vật giúp chuyển một lá thư quan trọng qua những hòn đảo mây, gặp các cư dân kỳ lạ và chọn cách hợp tác.', themeId: 'fantasy', goalId: 'help' },
  { id: 'fantasy_moon_garden', title: 'Khu vườn trăng non', premise: 'Những bông hoa phát sáng trong khu vườn phép thuật chỉ nở khi các bạn biết lắng nghe và chia sẻ với nhau.', themeId: 'fantasy', goalId: 'sharing' },
  { id: 'galaxy_rover', title: 'Xe thám hiểm tí hon', premise: 'Một xe thám hiểm nhỏ bị lạc gần trạm không gian; nhân vật phối hợp với bạn bè và nhờ phi hành gia hỗ trợ an toàn.', themeId: 'galaxy', goalId: 'ask_help' },
  { id: 'galaxy_star_signal', title: 'Tín hiệu từ ngôi sao xanh', premise: 'Nhân vật nhận tín hiệu nhấp nháy từ một hành tinh thân thiện và cùng phi hành đoàn giải mã bằng quan sát, thử nghiệm an toàn.', themeId: 'galaxy', goalId: 'help' },
  { id: 'fantasy_dragon_promise', title: 'Lời hứa với rồng con', premise: 'Nhân vật vô tình làm thất lạc món đồ của rồng con và cần thành thật, cùng bạn tìm cách khắc phục.', themeId: 'fantasy', goalId: 'honesty' },
];

export const getStoryIdea = id => storyIdeas.find(idea => idea.id === id) ?? null;

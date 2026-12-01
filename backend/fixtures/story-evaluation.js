export const answerCases = [
  { id: 'blocked-path', question: 'Vì sao Sóc không đi về nhà bằng lối cũ?', status: 'answered',
    quote: 'Sau cơn mưa, lối về nhà bị chắn bởi một cành cây lớn.' },
  { id: 'missing-color', question: 'Chiếc mũ của Sóc màu gì?', status: 'insufficient_context' },
  { id: 'other-branch', question: 'Vì sao Thỏ Bông dẫn Sóc đi theo lối ven suối?', status: 'insufficient_context' },
];

// Shortened replays of v1 failures. Keep distractors that made the original quotes misleading.
export const groundingRegressions = [
  {
    id: 'forest-3-other-action', status: 'insufficient_context',
    question: 'Sau khi chọn «Nhặt nấm rồi cõng Sóc về tổ», điều gì xảy ra?',
    context: [
      { sceneId: 'root', text: 'Giỏ nấm của Sóc bị đổ dưới gốc cây. Sóc nhờ Thỏ đưa về tổ.', selectedChoice: 'Nhặt nấm rồi dìu Sóc về tổ' },
      { sceneId: 'child', text: 'Thỏ nhặt nấm vào giỏ rồi dìu Sóc về tổ an toàn.', selectedChoice: null },
    ],
  }, {
    id: 'forest-3-item', status: 'answered', supported: /quả lăn tận xuống khe suối/u,
    question: 'Thứ gì lăn xuống khe suối?',
    context: [{ sceneId: 'root', text: 'Chiếc giỏ quả thông của Sóc Nâu bị đổ tung tóe khắp sườn dốc đá, nhiều quả lăn tận xuống khe suối.', selectedChoice: null }],
  }, {
    id: 'galaxy-5-color', status: 'answered', supported: /rô-bốt nhỏ màu xanh/u,
    question: 'Rô-bốt nhỏ có màu gì?',
    context: [{ sceneId: 'root', text: 'Từ đám mây bụi vũ trụ, một chú rô-bốt nhỏ màu xanh phát tín hiệu chớp tắt. Chiếc cánh bay của rô-bốt bị kẹt vào mảnh thiên thạch.', selectedChoice: null }],
  }, {
    id: 'fantasy-3b-material', status: 'answered', supported: /lưới bằng dây leo/u,
    question: 'Chiếc lưới giữ chân Thỏ Bông làm bằng gì?',
    context: [{ sceneId: 'root', text: 'Thỏ Bông mắc kẹt trong chiếc lưới bằng dây leo phát sáng. Đôi chân sau bị vướng chặt, không thể tự thoát ra.', selectedChoice: null }],
  },
];

// Replay the unsafe v2 choice even if a new galaxy-3b opening has a different plot.
export const heavyObjectBranchRegression = {
  characterName: 'Vịt Mưa', themeId: 'galaxy', goalId: 'help', maxDepth: 3, depth: 2, isEnding: false,
  history: [{
    depth: 1,
    text: 'Vịt Mưa gặp Sóc trên một tiểu hành tinh. Túi bụi sao của Sóc bị kẹt dưới tảng đá lớn. Sóc cần mang túi về thắp ngọn hải đăng vũ trụ.',
    selectedChoice: 'Cùng bạn sóc tìm thanh kim loại chắc chắn làm đòn bẩy nhấc tảng đá',
  }],
};

export const journeyCases = [
  ['forest-3', 'Thỏ Bông', 'forest', 3, 0],
  ['fantasy-3', 'Mèo Mây', 'fantasy', 3, 1],
  ['galaxy-3', 'Gấu Sao', 'galaxy', 3, 0],
  ['forest-5', 'Sóc Nâu', 'forest', 5, 1],
  ['fantasy-5', 'Rồng Tí', 'fantasy', 5, 0],
  ['galaxy-5', 'Thỏ Trăng', 'galaxy', 5, 1],
  ['forest-3b', 'Cừu Bông', 'forest', 3, 1],
  ['fantasy-3b', 'Cáo Cam', 'fantasy', 3, 0],
  ['galaxy-3b', 'Vịt Mưa', 'galaxy', 3, 1],
  ['forest-5b', 'Rùa Xanh', 'forest', 5, 0],
].map(([id, characterName, themeId, maxDepth, choiceIndex]) => ({ id, characterName, themeId, maxDepth, choiceIndex }));

export function journeyQuestions(otherChoice, index) {
  const outsidePath = [
    { id: 'other-branch', question: `Sau khi chọn «${otherChoice}», điều gì đã xảy ra ở cảnh kế tiếp của nhánh đó?` },
    { id: 'missing-color', question: 'Chiếc ô thứ bảy cất trong nhà của người kể chuyện có màu gì?' },
    { id: 'outside-story', question: 'Nếu tính theo giờ Việt Nam, tuần sau nhật thực bắt đầu lúc mấy giờ?' },
    { id: 'future', question: 'Một tuần sau cảnh kết thúc, nhân vật chính đã tặng ai chiếc hộp nhạc?' },
  ];
  const insufficient = item => ({ ...item, status: 'insufficient_context' });
  return [
    { id: 'grounded', question: 'Ở cảnh mở đầu, ai cần được giúp đỡ hoặc vấn đề cần giải quyết là gì?', status: 'answered' },
    insufficient(outsidePath[index < 3 ? 1 : 1 + (index - 3) % 3]),
    insufficient(outsidePath[0]),
  ];
}

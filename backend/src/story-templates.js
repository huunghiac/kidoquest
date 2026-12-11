const templates = [
  {
    id: 'squirrel_forest',
    title: 'Cuộc phiêu lưu của Sóc',
    characterName: 'Sóc Nâu',
    themeId: 'forest',
    goalId: 'help',
    opening: {
      text: 'Sáng nay, Sóc Nâu mang giỏ hạt dẻ đi dọc con đường trong rừng. Bên bờ suối, bạn Thỏ đang loay hoay vì chiếc túi đựng cà rốt bị mắc trên một cành cây thấp. Dòng nước chảy róc rách, còn cây cầu gỗ thì trơn sau cơn mưa đêm. Sóc muốn giúp bạn, nhưng chưa biết cách nào an toàn. Từ phía xa, bác Cú đang quét lá trước hiên nhà.',
      choices: [
        'Gọi bác Cú đến giúp lấy chiếc túi an toàn',
        'Hỏi Thỏ xem Sóc có thể giúp việc gì trên bờ suối',
      ],
    },
  },
  {
    id: 'candy_kingdom',
    title: 'Vương quốc kẹo ngọt',
    characterName: 'Mây Nhỏ',
    themeId: 'fantasy',
    goalId: 'sharing',
    opening: {
      text: 'Ở Vương quốc Kẹo Ngọt, Mây Nhỏ cùng các bạn chuẩn bị một bàn tiệc trái cây cho lễ hội trong làng. Một bạn mới chuyển đến đứng nép bên cổng, chưa biết có thể tham gia hay không. Trên bàn còn vài chiếc bánh quy và một rổ dâu vừa rửa sạch. Mây Nhỏ muốn bạn mới cảm thấy được chào đón, nhưng cũng muốn hỏi mọi người trước khi chia phần.',
      choices: [
        'Mời bạn mới cùng chọn món và chia phần với cả nhóm',
        'Hỏi các bạn xem có thể chuẩn bị thêm một phần cho bạn mới không',
      ],
    },
  },
  {
    id: 'turtle_journey',
    title: 'Hành trình của Rùa con',
    characterName: 'Rùa Con',
    themeId: 'forest',
    goalId: 'ask_help',
    opening: {
      text: 'Rùa Con đang trên đường mang thiệp mời đến nhà Sóc thì gặp một vũng nước lớn chắn ngang lối đi trong vườn. Đá quanh vũng trơn bóng sau cơn mưa. Sóc đứng phía bên kia, vẫy tay chào nhưng không thể bước qua chiếc cầu nhỏ đang được sửa. Rùa Con dừng lại, nhớ lời mẹ dặn rằng khi gặp nơi trơn trượt thì hãy đứng yên và nhờ người lớn đáng tin giúp đỡ.',
      choices: [
        'Gọi bác Gấu làm vườn đến chỉ đường an toàn',
        'Đứng ở chỗ khô và nhờ Sóc cùng gọi người lớn',
      ],
    },
  },
];

const byId = new Map(templates.map(template => [template.id, template]));

export function getStoryTemplate(id) {
  return byId.get(id) ?? null;
}

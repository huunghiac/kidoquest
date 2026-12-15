export const OFFLINE_DEMO_MODEL = 'kidoquest-offline-demo-v1';

const settings = {
  forest: { friend: 'Sóc Nâu', helper: 'Bác Gấu', place: 'khu rừng xanh', obstacle: 'cành cây lớn', route: 'lối mòn ven suối' },
  fantasy: { friend: 'Rồng Con', helper: 'cô Tiên Mây', place: 'thung lũng phép màu', obstacle: 'phiến đá lớn', route: 'con đường hoa phát sáng' },
  galaxy: { friend: 'Rô-bốt Tí Hon', helper: 'chị Phi Hành Gia', place: 'trạm không gian', obstacle: 'cánh cửa kim loại bị kẹt', route: 'hành lang có đèn xanh' },
};

function setting(themeId) {
  return settings[themeId] ?? settings.forest;
}

export function offlineOpening({ characterName, themeId, goalId = 'help' }) {
  const place = setting(themeId);
  if (goalId === 'sharing') {
    return {
      title: `${characterName} và giỏ quả sẻ chia`,
      text: `${characterName} và ${place.friend} cùng muốn dùng giỏ quả mọng sau buổi khám phá ${place.place}. Trong giỏ chỉ còn vài quả, còn hai bạn thì đều đói. ${characterName} dừng lại để nghĩ cách chia sẻ sao cho cả hai cùng vui.`,
      choices: [`Hỏi ${place.friend} rồi chia phần quả cho hai bạn`, `Rủ ${place.friend} cùng tìm thêm quả chín an toàn`],
    };
  }
  if (goalId === 'honesty') {
    return {
      title: `Lời thật của ${characterName}`,
      text: `Trong lúc xếp đồ ở ${place.place}, ${characterName} vô ý làm đổ hộp màu của ${place.friend}. Bạn chưa nhìn thấy chuyện vừa xảy ra. ${characterName} hơi lo, nhưng biết mình có thể nói thật và cùng bạn dọn dẹp.`,
      choices: [`Nói thật với ${place.friend} và xin cùng dọn`, `Nhờ ${place.helper} giúp mình giải thích và sửa lại`],
    };
  }
  if (goalId === 'ask_help') {
    return {
      title: `Lối đi an toàn của ${characterName}`,
      text: `${characterName} đang khám phá ${place.place} thì gặp một việc khó: ${place.obstacle} chắn lối đi. ${characterName} nhận ra mình không nên tự xử lý và có thể nhờ một người lớn đáng tin giúp tìm đường an toàn.`,
      choices: [`Gọi ${place.helper} đến giúp`, `Nói rõ tình huống với ${place.friend} rồi cùng tìm người lớn`],
    };
  }
  return {
    title: `${characterName} giúp bạn ở ${place.place}`,
    text: `${characterName} đang khám phá ${place.place} thì nghe ${place.friend} gọi giúp đỡ. Một ${place.obstacle} chắn ngang lối đi. ${characterName} đứng cách xa vật cản và cùng bạn nghĩ cách an toàn.`,
    choices: [`Gọi ${place.helper} đến giúp`, `Tìm ${place.route} an toàn`],
  };
}

export function offlineBranch({ characterName, themeId, goalId = 'help', depth, isEnding, history }) {
  const place = setting(themeId);
  const selectedChoice = history.at(-1)?.selectedChoice ?? '';
  if (goalId === 'sharing') {
    return isEnding
      ? { text: `${characterName} và ${place.friend} cùng chia sẻ phần quả vừa tìm được. Hai bạn hỏi ý nhau, chia vừa đủ và vui vẻ tiếp tục chuyến khám phá.`, choices: [] }
      : { text: `${characterName} lắng nghe ý kiến của ${place.friend}. Hai bạn cùng chọn cách chia sẻ phù hợp, rồi để dành một ít cho chuyến đi tiếp theo.`, choices: ['Chia đều phần còn lại', 'Cùng tìm thêm và chia sau'] };
  }
  if (goalId === 'honesty') {
    return isEnding
      ? { text: `${characterName} nói thật về chuyện đã xảy ra. ${place.friend} cùng ${place.helper} giúp dọn dẹp, rồi các bạn nghĩ cách cất đồ cẩn thận hơn.`, choices: [] }
      : { text: `${characterName} bình tĩnh kể lại sự việc. ${place.friend} lắng nghe và cùng nghĩ cách sửa lại món đồ, không ai bị trách mắng.`, choices: ['Cùng nhau dọn dẹp', 'Nhờ người lớn chỉ cách sửa'] };
  }
  if (goalId === 'ask_help') {
    return isEnding
      ? { text: `${place.helper} đã đến hỗ trợ và kiểm tra khu vực. ${characterName} cùng ${place.friend} đi theo lối an toàn, vui vì đã biết nhờ giúp đỡ đúng lúc.`, choices: [] }
      : { text: `${place.helper} lắng nghe ${characterName} mô tả việc khó và cùng các bạn chọn cách an toàn. ${characterName} thấy nhẹ nhõm khi đã biết nhờ giúp đỡ.`, choices: ['Hỏi người lớn về bước tiếp theo', 'Cùng bạn chờ người lớn kiểm tra'] };
  }
  const askedForAdult = /gọi|nhờ|người lớn|bác gấu|cô tiên|phi hành gia/i.test(selectedChoice);

  if (isEnding) {
    const text = askedForAdult
      ? `${place.helper} đến hỗ trợ và kiểm tra lối đi. ${characterName} cùng ${place.friend} về nơi an toàn vì các bạn đã nhờ người lớn xử lý vật cản.`
      : `${characterName} và ${place.friend} đi theo ${place.route}, nơi không có vật cản. Hai bạn đến chỗ an toàn vì đã chọn đường vòng thay vì tự xử lý ${place.obstacle}.`;
    return { text, choices: [] };
  }

  const text = askedForAdult
    ? `${place.helper} đã tới và đảm bảo khu vực an toàn. ${characterName} hỏi ${place.friend} xem bạn muốn nghỉ một chút hay cùng xem bản đồ.${depth > 2 ? ' Cả nhóm tiếp tục đi chậm và ở cạnh nhau.' : ''}`
    : `${characterName} và ${place.friend} tìm thấy ${place.route}. Từ đó, các bạn nhìn thấy biển chỉ đường và một điểm nghỉ gần bên.`;
  return { text, choices: ['Cùng xem bản đồ', 'Nghỉ ở nơi an toàn'] };
}

export function offlineAnswer({ question = '', context }) {
  const current = context.at(-1);
  if (!current) return { status: 'insufficient_context', answer: null, evidence: [] };

  const safetyQuestion = /(?:vì sao|tại sao|sao).*(?:khoảng cách|đứng xa|vật nặng|vật cản|vật chắn|an toàn)|(?:khoảng cách|đứng xa|vật nặng|vật cản|vật chắn).*(?:vì sao|tại sao|an toàn)/iu.test(question);
  const hazardScene = [...context].reverse().find(scene =>
    /vật nặng|vật cản|vật chắn|cành cây lớn|phiến đá lớn|cửa kim loại bị kẹt/iu.test(scene.text));
  if (safetyQuestion && hazardScene) {
    const quote = (hazardScene.text.match(/[^.!?]+[.!?]+|[^.!?]+$/gu) ?? [])
      .find(sentence => /vật nặng|vật cản|vật chắn|cành cây lớn|phiến đá lớn|cửa kim loại bị kẹt/iu.test(sentence))?.trim();
    if (quote) return {
      status: 'answered',
      answer: 'Bunny nên đứng xa vì vật nặng có thể dịch chuyển hoặc đổ xuống nếu bị tác động, khiến bạn bị thương. Bunny không nên tự nâng hay đẩy mà hãy nhờ người lớn xử lý.',
      evidence: [{ sceneId: hazardScene.sceneId, quote }],
    };
  }

  const sentences = current.text.match(/[^.!?]+[.!?]+|[^.!?]+$/gu) ?? [];
  const explanation = sentences.find(sentence => /\b(vì|nên|do|để)\b/iu.test(sentence)) ?? sentences.at(-1);
  const quote = explanation?.trim();
  if (!quote) return { status: 'insufficient_context', answer: null, evidence: [] };
  const causalParts = quote.match(/^(.+?)\s+(?:vì|do|bởi vì)\s+(.+?)[.!?]*$/iu);
  const resultParts = quote.match(/^(.+?)\s+nên\s+(.+?)[.!?]*$/iu);
  let answer;
  if (causalParts) {
    const result = causalParts[1].trim();
    answer = `Nguyên nhân là ${causalParts[2].replace(/[.!?]+$/u, '')}, nên ${result.charAt(0).toLocaleLowerCase('vi')}${result.slice(1)}`;
  } else if (resultParts) {
    const cause = resultParts[1].trim();
    answer = `${resultParts[2].replace(/[.!?]+$/u, '')} xảy ra vì ${cause.charAt(0).toLocaleLowerCase('vi')}${cause.slice(1)}`;
  } else if (/mưa/iu.test(current.text) && /chắn|cành cây|vật cản/iu.test(current.text)) {
    answer = 'Sau cơn mưa, vật cản chắn lối cũ nên nhân vật cần chọn đường khác an toàn';
  } else return { status: 'insufficient_context', answer: null, evidence: [] };
  return { status: 'answered', answer: `${answer.replace(/[.!?]*$/u, '')}.`, evidence: [{ sceneId: current.sceneId, quote }] };
}

export function isOfflineDemo(env = process.env) {
  return env.KIDOQUEST_DEMO_MODE === '1';
}

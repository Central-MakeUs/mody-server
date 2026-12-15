"use strict";

// 회원 · 운영 화면. 경로(/admin/members 등)로 탭을 고르고, 로그인은 /admin 콘솔에 맡긴다.
const $ = (selector, root = document) => root.querySelector(selector);
const VIEWS = {
  members: { path: "/admin/members", title: "회원 관리" },
  groups: { path: "/admin/groups", title: "그룹 페이지" },
  reports: { path: "/admin/reports", title: "신고 처리" },
  announcements: { path: "/admin/announcements", title: "공지 푸시" },
  notices: { path: "/admin/notices", title: "공지사항" },
  feedbacks: { path: "/admin/feedbacks", title: "의견함" },
  stats: { path: "/admin/stats", title: "통계" },
  audit: { path: "/admin/audit", title: "작업 이력" },
};
const LOGIN_LABELS = {
  KAKAO: "카카오",
  APPLE: "애플",
  GOOGLE: "구글",
  ANDROIDTEST: "심사용(AOS)",
  IOSTEST: "심사용(iOS)",
};
let config, admin;

async function api(path, options = {}) {
  const response = await fetch(path, {
    credentials: "same-origin",
    ...options,
    headers: {
      "X-CSRF-Token": admin?.csrfToken ?? config?.csrfToken ?? "",
      ...options.headers,
    },
  });
  const payload = await response.json().catch(() => null);
  if (!response.ok || !payload?.isSuccess) {
    const error = new Error(payload?.message ?? "요청을 처리하지 못했어요. 잠시 후 다시 시도해주세요.");
    error.status = response.status;
    throw error;
  }
  return payload.result;
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = text;
  return node;
}

function safeImage(value) {
  if (typeof value !== "string" || !value.trim()) return "";
  try {
    const url = new URL(value, location.origin);
    return ["https:", "http:"].includes(url.protocol) ? url.href : "";
  } catch {
    return "";
  }
}

function fmt(value, withTime = true) {
  if (!value) return "—";
  const [date, time = ""] = value.split("T");
  return withTime ? `${date} ${time.slice(0, 5)}` : date;
}

function num(value) {
  return Number(value ?? 0).toLocaleString("ko-KR");
}

function message(id, text = "", error = false) {
  const node = $(id);
  node.textContent = text;
  node.classList.toggle("error", error);
}

function kstToday() {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Seoul" }).format(new Date());
}

function age(birthDate) {
  if (!birthDate) return null;
  const [y, m, d] = birthDate.split("-").map(Number);
  const [ty, tm, td] = kstToday().split("-").map(Number);
  return ty - y - (tm < m || (tm === m && td < d) ? 1 : 0);
}

function ageText(birthDate) {
  const years = age(birthDate);
  return years == null ? "—" : `만 ${years}세`;
}

function commentText(comment) {
  if (comment.content) return comment.content;
  return comment.emojiId ? `:mody-${comment.emojiId}: (이모지)` : "";
}

function groupLink(id, name) {
  const link = el("a", null, name ?? `그룹 #${id}`);
  link.href = `/admin/groups?groupId=${encodeURIComponent(id)}`;
  return link;
}

function chip(text, tone = "") {
  return el("span", `chip ${tone}`.trim(), text);
}

function currentView() {
  return Object.keys(VIEWS).find((key) => location.pathname === VIEWS[key].path) ?? "members";
}

/* ---------- 회원 관리 ---------- */
const members = { cursor: null, loading: false, generation: 0 };

async function loadMemberSummary() {
  try {
    const summary = await api("/api/v1/admin/members/summary");
    $("#m-total").textContent = num(summary.totalCount);
    $("#m-active").textContent = num(summary.activeCount);
    $("#m-joined").textContent = num(summary.joinedLast7Days);
    $("#m-withdrawn").textContent = num(summary.withdrawnLast7Days);
  } catch (error) {
    message("#member-message", `집계를 불러오지 못했어요. ${error.message}`, true);
  }
}

function memberQuery(cursor) {
  const form = $("#member-filters");
  const params = new URLSearchParams({ size: "30" });
  for (const name of ["keyword", "state", "loginType"]) {
    const value = form.elements[name].value.trim();
    if (value) params.set(name, value);
  }
  if (cursor) params.set("cursor", cursor);
  return params;
}

function memberRow(item, profile) {
  const row = el("tr", "clickable");
  row.tabIndex = 0;
  const who = el("td");
  const cell = el("div", "member-cell");
  const avatar = el("img", "avatar");
  avatar.alt = "";
  avatar.loading = "lazy";
  const src = safeImage(item.profileImageUrl);
  if (src) avatar.src = src;
  const name = el("div");
  name.append(el("strong", null, item.nickname), el("div", "muted", `ID ${item.id}`));
  cell.append(avatar, name);
  who.append(cell);
  const logins = el("td");
  (item.loginTypes.length ? item.loginTypes : ["—"]).forEach((type) =>
    logins.append(chip(LOGIN_LABELS[type] ?? type)),
  );
  const groups = el("td");
  const joined = profile?.groups ?? [];
  if (!joined.length) groups.append(el("span", "muted", "—"));
  joined.forEach((group, index) => {
    if (index) groups.append(", ");
    const link = groupLink(group.id, group.name);
    link.addEventListener("click", (event) => event.stopPropagation());
    groups.append(link);
  });
  row.append(
    who,
    el("td", null, ageText(profile?.birthDate)),
    logins,
    el("td", null, fmt(item.createdAt, false)),
    groups,
    el("td", null, num(item.recordCount)),
    el("td", null, fmt(item.lastRecordAt)),
  );
  const state = el("td");
  state.append(item.active ? chip("활성", "ok") : chip(`탈퇴 ${fmt(item.deletedAt, false)}`, "off"));
  row.append(state);
  const open = () => openMember(item.id);
  row.addEventListener("click", open);
  row.addEventListener("keydown", (event) => {
    if (event.key === "Enter") open();
  });
  return row;
}

async function loadMembers(reset) {
  if (members.loading && !reset) return;
  const generation = reset ? ++members.generation : members.generation;
  members.loading = true;
  if (reset) {
    members.cursor = null;
    $("#member-rows").replaceChildren();
  }
  message("#member-message", "회원을 불러오고 있어요.");
  try {
    const page = await api(`/api/v1/admin/members?${memberQuery(members.cursor)}`);
    if (generation !== members.generation) return;
    page.items.forEach((item) => $("#member-rows").append(memberRow(item, page.profiles?.[item.id])));
    members.cursor = page.nextCursor;
    $("#member-more").hidden = !page.hasMore;
    message("#member-message", $("#member-rows").children.length ? "" : "조건에 맞는 회원이 없어요.");
  } catch (error) {
    if (generation === members.generation) message("#member-message", error.message, true);
  } finally {
    if (generation === members.generation) members.loading = false;
  }
}

function kv(pairs) {
  const grid = el("div", "kv");
  pairs.forEach(([label, value]) => {
    const box = el("div");
    box.append(el("span", null, label), el("strong", null, value));
    grid.append(box);
  });
  return grid;
}

function section(title, ...children) {
  const node = el("section");
  node.append(el("h3", null, title), ...children);
  return node;
}

async function openMember(id) {
  const dialog = $("#member-detail");
  const body = $("#member-detail-body");
  body.replaceChildren(el("p", "message", "회원 정보를 불러오고 있어요."));
  if (!dialog.open) dialog.showModal();
  try {
    const d = await api(`/api/v1/admin/members/${encodeURIComponent(id)}`);
    $("#member-detail-title").textContent = `${d.nickname} · ID ${d.id}`;
    const status = d.active ? "활성" : `탈퇴 (${fmt(d.deletedAt)})`;
    const logins = el("div");
    d.logins.forEach((login) =>
      logins.append(chip(`${LOGIN_LABELS[login.loginType] ?? login.loginType} · ${fmt(login.linkedAt, false)}`,
        login.active ? "" : "off")),
    );
    const groups = el("div");
    if (!d.groups.length) groups.append(el("p", "muted", "참여한 그룹이 없어요."));
    d.groups.forEach((group) => {
      const line = el("div");
      const link = el("a", null, group.name);
      link.href = `/admin/groups?groupId=${encodeURIComponent(group.id)}`;
      line.append(
        link,
        " ",
        chip(group.memberStatus === "JOINED" ? "참여 중" : "나감", group.memberStatus === "JOINED" ? "ok" : "off"),
        el("span", "muted", ` 참여 ${fmt(group.joinedAt, false)}${group.leftAt ? ` · 나감 ${fmt(group.leftAt, false)}` : ""}`),
      );
      if (!group.groupActive) line.append(" ", chip("삭제된 그룹", "off"));
      groups.append(line);
    });
    const devices = el("div");
    if (!d.devices.length) devices.append(el("p", "muted", "등록된 푸시 기기가 없어요."));
    d.devices.forEach((device) =>
      devices.append(chip(`${device.platform} · ${device.enabled ? "수신" : "꺼짐"} · ${fmt(device.lastSeenAt)}`,
        device.enabled ? "" : "off")),
    );
    const thumbs = el("div", "thumbs");
    d.recentRecords.forEach((record) => {
      const figure = el("figure");
      const img = el("img");
      img.alt = "";
      img.loading = "lazy";
      const src = safeImage(record.imageUrl);
      if (src) img.src = src;
      figure.append(img, el("figcaption", null, `${record.type === "MEAL" ? "식사" : "운동"} · ${fmt(record.uploadedAt, false)}`));
      thumbs.append(figure);
    });
    const feedLink = el("a", null, "인증 피드에서 이 회원 기록 보기");
    feedLink.href = `/admin?memberId=${encodeURIComponent(d.id)}&from=2026-01-01`;
    const c = d.counts;
    body.replaceChildren(
      section("기본 정보", kv([
        ["상태", status],
        ["가입일", fmt(d.createdAt)],
        ["생년월일", d.birthDate ? `${d.birthDate} (${ageText(d.birthDate)})` : "—"],
        ["목표 체중", d.targetWeightKg ? `${d.targetWeightKg}kg` : "—"],
        ["건강 앱 연동", d.healthConnection === "CONNECTED" ? "연결됨" : "연결 안 됨"],
        ["그룹 온보딩", d.groupOnboardingCompleted ? "완료" : "미완료"],
        ["로그인 세션", `${d.activeSessions}개`],
      ])),
      section("가입 경로", logins),
      section("활동", kv([
        ["식사 기록", num(c.mealRecords)],
        ["운동 기록", num(c.exerciseRecords)],
        ["챌린지 인증", num(c.challengeProofs)],
        ["댓글", num(c.comments)],
        ["걸음 기록 일수", num(c.stepDays)],
        ["누적 걸음", num(c.totalSteps)],
        ["최근 기록", fmt(c.lastRecordAt)],
        ["한 신고", num(c.reportsMade)],
        ["받은 신고", num(c.reportsReceived)],
      ])),
      section("그룹", groups),
      section("푸시 기기", devices),
      section("최근 기록", thumbs.children.length ? thumbs : el("p", "muted", "기록이 없어요."), el("p", null, ""), feedLink),
    );
  } catch (error) {
    body.replaceChildren(el("p", "message error", error.message));
  }
}

/* ---------- 신고 처리 ---------- */
const reports = { cursor: null, loading: false, generation: 0, state: "PENDING", kind: "records", busy: false };
const RESOLUTION_LABELS = { HIDDEN: "숨김", DISMISSED: "기각" };

function canWrite() {
  return admin?.role !== "VIEWER";
}

async function loadReportSummary() {
  try {
    const comments = reports.kind === "comments";
    const summary = await api(`/api/v1/admin/reports${comments ? "/comments" : ""}/summary`);
    $("#r-pending-label").textContent = comments ? "처리 대기 댓글" : "처리 대기 기록";
    $("#r-pending-records").textContent = num(comments ? summary.pendingComments : summary.pendingRecords);
    $("#r-pending-reports").textContent = num(summary.pendingReports);
    $("#r-hidden").textContent = num(summary.hiddenLast7Days);
    $("#r-dismissed").textContent = num(summary.dismissedLast7Days);
  } catch (error) {
    message("#report-message", `집계를 불러오지 못했어요. ${error.message}`, true);
  }
}

async function resolveReport(item, action) {
  if (reports.busy) return;
  const label = action === "hide" ? "숨김" : "기각";
  const warning = action === "hide"
    ? "이 기록을 숨기면 기록, 댓글, 모든 그룹 공유가 삭제돼요. 되돌릴 수 없어요."
    : "신고를 기각하면 기록은 그대로 두고 신고만 처리 완료돼요.";
  if (!window.confirm(`${warning}\n\n기록 ID ${item.recordId}을(를) ${label} 처리할까요?`)) return;
  reports.busy = true;
  try {
    const result = await api(`/api/v1/admin/reports/records/${encodeURIComponent(item.recordId)}/${action}`, {
      method: "POST",
    });
    message("#report-message", `기록 ${result.recordId}: 신고 ${result.resolvedReports}건을 ${label} 처리했어요.`);
    loadReportSummary();
    loadReports(true);
  } catch (error) {
    message("#report-message", error.message, true);
  } finally {
    reports.busy = false;
  }
}

async function resolveCommentReport(item, action) {
  if (reports.busy) return;
  const label = action === "hide" ? "숨김" : "기각";
  const warning = action === "hide"
    ? "이 댓글을 숨기면 댓글이 삭제돼요. 되돌릴 수 없어요."
    : "신고를 기각하면 댓글은 그대로 두고 신고만 처리 완료돼요.";
  if (!window.confirm(`${warning}\n\n댓글 ID ${item.commentId}을(를) ${label} 처리할까요?`)) return;
  reports.busy = true;
  try {
    const result = await api(`/api/v1/admin/reports/comments/${encodeURIComponent(item.commentId)}/${action}`, {
      method: "POST",
    });
    message("#report-message", `댓글 ${result.commentId}: 신고 ${result.resolvedReports}건을 ${label} 처리했어요.`);
    loadReportSummary();
    loadReports(true);
  } catch (error) {
    message("#report-message", error.message, true);
  } finally {
    reports.busy = false;
  }
}

function reportActions(item, onResolve) {
  const actions = el("div", "report-actions");
  if (item.pendingCount > 0) {
    const hide = el("button", "danger-button", "숨김");
    hide.type = "button";
    const dismiss = el("button", "secondary-button", "기각");
    dismiss.type = "button";
    hide.disabled = dismiss.disabled = !canWrite();
    if (!canWrite()) hide.title = dismiss.title = "조회 전용 권한이에요.";
    hide.addEventListener("click", () => onResolve(item, "hide"));
    dismiss.addEventListener("click", () => onResolve(item, "dismiss"));
    actions.append(hide, dismiss);
  }
  return actions;
}

function commentReportCard(item) {
  const card = el("article", "report-card comment-report");
  const quote = el("blockquote", "comment-quote", item.recordId ? commentText(item) : "댓글을 찾을 수 없어요.");
  const body = el("div");
  const type = item.recordType === "MEAL" ? "식사" : item.recordType === "EXERCISE" ? "운동" : "기록";
  const where = el("h3");
  where.append(`${type} · ${item.recordTitle ?? "제목 없음"} `);
  if (item.groupId) where.append(el("span", "muted", "· "), groupLink(item.groupId, item.groupName));
  body.append(where);
  const author = el("p");
  author.append("작성자 ");
  if (item.authorId) {
    const link = el("a", null, `${item.authorNickname} (ID ${item.authorId})`);
    link.href = "#";
    link.addEventListener("click", (event) => {
      event.preventDefault();
      openMember(item.authorId);
    });
    author.append(link);
  } else {
    author.append("알 수 없음");
  }
  author.append(el("span", "muted", ` · 작성 ${fmt(item.createdAt)}`));
  const state = el("p");
  state.append(
    chip(`신고 ${num(item.reportCount)}건`, "warn"),
    item.pendingCount > 0 ? chip(`대기 ${num(item.pendingCount)}`, "") : chip(RESOLUTION_LABELS[item.resolution] ?? "처리 완료", "ok"),
    item.commentActive ? chip("게시 중", "ok") : chip("삭제됨", "off"),
  );
  const when = el("p", "muted",
    `첫 신고 ${fmt(item.firstReportedAt)} · 최근 신고 ${fmt(item.lastReportedAt)}${item.resolvedAt ? ` · 처리 ${fmt(item.resolvedAt)}` : ""}`);
  const who = el("p", "muted", `신고자: ${item.reporters.map((r) => r.nickname).join(", ")}${item.reportCount > item.reporters.length ? " 외" : ""}`);
  body.append(author, state, when, who);
  card.append(quote, body, reportActions(item, resolveCommentReport));
  return card;
}

function reportCard(item) {
  const card = el("article", "report-card");
  const src = safeImage(item.imageUrl);
  let img = el("div", "no-image", "사진 없음");
  if (src) {
    img = el("img");
    img.alt = item.title ?? "신고된 기록";
    img.loading = "lazy";
    img.src = src;
  }
  const body = el("div");
  const type = item.recordType === "MEAL" ? "식사" : item.recordType === "EXERCISE" ? "운동" : "기록";
  body.append(el("h3", null, `${type} · ${item.title ?? "제목 없음"}`));
  const author = el("p");
  author.append("작성자 ");
  if (item.authorId) {
    const link = el("a", null, `${item.authorNickname} (ID ${item.authorId})`);
    link.href = "#";
    link.addEventListener("click", (event) => {
      event.preventDefault();
      openMember(item.authorId);
    });
    author.append(link);
  } else {
    author.append("알 수 없음");
  }
  author.append(el("span", "muted", ` · 업로드 ${fmt(item.uploadedAt)}`));
  const state = el("p");
  state.append(
    chip(`신고 ${num(item.reportCount)}건`, "warn"),
    item.pendingCount > 0 ? chip(`대기 ${num(item.pendingCount)}`, "") : chip(RESOLUTION_LABELS[item.resolution] ?? "처리 완료", "ok"),
    item.recordActive ? chip("게시 중", "ok") : chip("삭제됨", "off"),
  );
  const when = el("p", "muted",
    `첫 신고 ${fmt(item.firstReportedAt)} · 최근 신고 ${fmt(item.lastReportedAt)}${item.resolvedAt ? ` · 처리 ${fmt(item.resolvedAt)}` : ""}`);
  const who = el("p", "muted", `신고자: ${item.reporters.map((r) => r.nickname).join(", ")}${item.reportCount > item.reporters.length ? " 외" : ""}`);
  body.append(author, state, when, who);
  card.append(img, body, reportActions(item, resolveReport));
  return card;
}

async function loadReports(reset) {
  if (reports.loading && !reset) return;
  const generation = reset ? ++reports.generation : reports.generation;
  reports.loading = true;
  if (reset) {
    reports.cursor = null;
    $("#report-list").replaceChildren();
  }
  const params = new URLSearchParams({ size: "20", state: reports.state });
  if (reports.cursor) params.set("cursor", reports.cursor);
  try {
    const comments = reports.kind === "comments";
    const page = await api(`/api/v1/admin/reports${comments ? "/comments" : ""}?${params}`);
    if (generation !== reports.generation) return;
    page.items.forEach((item) => $("#report-list").append(comments ? commentReportCard(item) : reportCard(item)));
    reports.cursor = page.nextCursor;
    $("#report-more").hidden = !page.hasMore;
    if (!$("#report-list").children.length) {
      message("#report-message", reports.state === "PENDING" ? "처리할 신고가 없어요." : "해당하는 신고가 없어요.");
    }
  } catch (error) {
    if (generation === reports.generation) message("#report-message", error.message, true);
  } finally {
    if (generation === reports.generation) reports.loading = false;
  }
}

/* ---------- 그룹 페이지 ---------- */
const groups = { cursor: null, loading: false, generation: 0 };
const CHALLENGE_PERIOD = { CURRENT: ["진행 중", "ok"], PAST: ["지난 챌린지", "off"], UPCOMING: ["예정", ""] };

function groupRow(item) {
  const row = el("tr", "clickable");
  row.tabIndex = 0;
  const name = el("td");
  name.append(el("strong", null, item.name), el("div", "muted", `ID ${item.id}`));
  row.append(
    name,
    el("td", null, item.code),
    el("td", null, num(item.memberCount)),
    el("td", null, num(item.recordsLast7Days)),
    el("td", null, fmt(item.lastRecordAt)),
    el("td", null, fmt(item.createdAt, false)),
  );
  const open = () => {
    history.pushState(null, "", `/admin/groups?groupId=${encodeURIComponent(item.id)}`);
    showGroups();
  };
  row.addEventListener("click", open);
  row.addEventListener("keydown", (event) => {
    if (event.key === "Enter") open();
  });
  return row;
}

async function loadGroups(reset) {
  if (groups.loading && !reset) return;
  const generation = reset ? ++groups.generation : groups.generation;
  groups.loading = true;
  if (reset) {
    groups.cursor = null;
    $("#group-rows").replaceChildren();
  }
  const params = new URLSearchParams({ size: "30" });
  const keyword = $("#group-filters").elements.keyword.value.trim();
  if (keyword) params.set("keyword", keyword);
  if (groups.cursor) params.set("cursor", groups.cursor);
  message("#group-message", "그룹을 불러오고 있어요.");
  try {
    const page = await api(`/api/v1/admin/group-pages?${params}`);
    if (generation !== groups.generation) return;
    page.items.forEach((item) => $("#group-rows").append(groupRow(item)));
    groups.cursor = page.nextCursor;
    $("#group-more").hidden = !page.hasMore;
    message("#group-message", $("#group-rows").children.length ? "" : "조건에 맞는 그룹이 없어요.");
  } catch (error) {
    if (generation === groups.generation) message("#group-message", error.message, true);
  } finally {
    if (generation === groups.generation) groups.loading = false;
  }
}

function table(headers, rows) {
  const wrap = el("div", "table-wrap");
  const node = el("table", "ops-table");
  const head = el("tr");
  headers.forEach((title) => head.append(el("th", null, title)));
  const thead = el("thead");
  thead.append(head);
  const tbody = el("tbody");
  rows.forEach((row) => tbody.append(row));
  node.append(thead, tbody);
  wrap.append(node);
  return wrap;
}

function groupMemberRow(member) {
  const row = el("tr", "clickable");
  row.tabIndex = 0;
  const who = el("td");
  who.append(el("strong", null, member.displayNickname || member.nickname), el("div", "muted", `계정 ${member.nickname} · ID ${member.memberId}`));
  const state = el("td");
  state.append(member.memberStatus === "JOINED" ? chip("참여 중", "ok") : chip("나감", "off"));
  if (!member.accountActive) state.append(" ", chip("탈퇴", "off"));
  row.append(who, el("td", null, member.birthDate ? `${ageText(member.birthDate)} (${member.birthDate})` : "—"), state,
    el("td", null, fmt(member.joinedAt)), el("td", null, fmt(member.leftAt)));
  const open = () => openMember(member.memberId);
  row.addEventListener("click", open);
  row.addEventListener("keydown", (event) => {
    if (event.key === "Enter") open();
  });
  return row;
}

async function groupFeed(groupId) {
  const box = el("div", "thumbs");
  const from = new Date(Date.now() - 364 * 86400000);
  const params = new URLSearchParams({
    groupId,
    from: new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Seoul" }).format(from),
    to: kstToday(),
    size: "24",
  });
  try {
    const page = await api(`/api/v1/admin/feed?${params}`);
    if (!page.items.length) return el("p", "muted", "최근 1년 기록이 없어요.");
    page.items.forEach((item) => {
      const figure = el("figure");
      const img = el("img");
      img.alt = "";
      img.loading = "lazy";
      const src = safeImage(item.imageUrl);
      if (src) img.src = src;
      const type = item.type === "MEAL" ? "식사" : item.type === "EXERCISE" ? "운동" : "챌린지";
      figure.append(img, el("figcaption", null, `${item.nickname} · ${type} · ${fmt(item.uploadedAt, false)}`));
      box.append(figure);
    });
  } catch (error) {
    return el("p", "message error", `기록을 불러오지 못했어요. ${error.message}`);
  }
  return box;
}

async function openGroup(groupId) {
  const body = $("#group-detail-body");
  body.replaceChildren(el("p", "message", "그룹 정보를 불러오고 있어요."));
  try {
    const [d, feed] = await Promise.all([
      api(`/api/v1/admin/group-pages/${encodeURIComponent(groupId)}`),
      groupFeed(groupId),
    ]);
    $("#crumb").textContent = `그룹 페이지 / ${d.name}`;
    document.title = `${d.name} · 모디 운영 콘솔`;
    const joined = d.members.filter((member) => member.memberStatus === "JOINED").length;
    const manage = el("a", null, "그룹 관리에서 이름 수정");
    manage.href = `/admin/challenges?view=groups&groupId=${encodeURIComponent(d.id)}`;
    const feedLink = el("a", null, "인증 피드에서 이 그룹 전체 기록 보기");
    feedLink.href = `/admin?groupId=${encodeURIComponent(d.id)}&from=2026-01-01`;
    const challenges = d.challenges.map((challenge) => {
      const row = el("tr");
      const period = el("td");
      const [label, tone] = CHALLENGE_PERIOD[challenge.period] ?? [challenge.period, ""];
      period.append(chip(label, tone));
      const title = el("td");
      const link = el("a", null, challenge.title ?? "제목 없음");
      link.href = `/admin?groupChallengeId=${encodeURIComponent(challenge.id)}&from=${challenge.startsOn}&to=${challenge.endsOn}`;
      title.append(link);
      if (challenge.globalWeeklyChallengeId) title.append(" ", chip("전체 챌린지"));
      row.append(period, title, el("td", null, `${challenge.startsOn} ~ ${challenge.endsOn}`),
        el("td", null, challenge.status), el("td", null, num(challenge.proofCount)));
      return row;
    });
    const comments = el("div", "comment-feed");
    if (!d.recentComments.length) comments.append(el("p", "muted", "댓글이 없어요."));
    d.recentComments.forEach((comment) => {
      const line = el("div", "comment-line");
      const type = comment.recordType === "MEAL" ? "식사" : comment.recordType === "EXERCISE" ? "운동" : "기록";
      line.append(
        el("strong", null, comment.nickname),
        el("span", "muted", ` · ${type} ${comment.recordTitle ?? ""} · ${fmt(comment.createdAt)}`),
        el("p", null, commentText(comment)),
      );
      comments.append(line);
    });
    body.replaceChildren(
      el("h2", null, `${d.name}${d.active ? "" : " (삭제된 그룹)"}`),
      section("기본 정보", kv([
        ["그룹 ID", d.id],
        ["초대 코드", d.code],
        ["만든 날", fmt(d.createdAt)],
        ["참여 중", `${num(joined)}명`],
        ["기록", num(d.recordCount)],
        ["최근 7일 기록", num(d.recordsLast7Days)],
        ["댓글", num(d.commentCount)],
      ]), el("p", null, ""), manage),
      section(`구성원 (${num(d.members.length)})`,
        d.members.length
          ? table(["닉네임", "나이", "상태", "참여", "나감"], d.members.map(groupMemberRow))
          : el("p", "muted", "구성원이 없어요.")),
      section("주간 챌린지",
        challenges.length
          ? table(["구분", "챌린지", "기간", "상태", "인증"], challenges)
          : el("p", "muted", "주간 챌린지가 없어요.")),
      section("최근 기록", feed, el("p", null, ""), feedLink),
      section("최근 댓글", comments),
    );
  } catch (error) {
    body.replaceChildren(el("p", "message error", error.message));
  }
}

function showGroups() {
  const groupId = new URLSearchParams(location.search).get("groupId");
  $("#group-list-view").hidden = Boolean(groupId);
  $("#group-detail-view").hidden = !groupId;
  if (groupId) {
    openGroup(groupId);
  } else {
    $("#crumb").textContent = VIEWS.groups.title;
    document.title = `${VIEWS.groups.title} · 모디 운영 콘솔`;
    if (!$("#group-rows").children.length) loadGroups(true);
  }
}

/* ---------- 공지 푸시 ---------- */
const announce = { cursor: null, loading: false, generation: 0, key: null, previewed: null, sending: false };
const TARGET_LABELS = { ALL: "전체", GROUP: "그룹", MEMBERS: "특정 회원" };
const SEND_STATUS = { QUEUED: ["대기", ""], SENDING: ["보내는 중", ""], SENT: ["완료", "ok"], FAILED: ["실패", "warn"] };

function announceTarget() {
  const form = $("#announce-form");
  const targetType = form.elements.targetType.value;
  const body = { targetType };
  if (targetType === "GROUP") body.groupId = form.elements.groupId.value.trim();
  if (targetType === "MEMBERS") {
    body.memberIds = form.elements.memberIds.value.split(/[\s,]+/).map((v) => v.trim()).filter(Boolean);
  }
  return body;
}

function resetAnnouncePreview() {
  announce.previewed = null;
  $("#announce-send").disabled = true;
  $("#announce-preview-result").textContent = "";
}

async function previewAnnouncement() {
  resetAnnouncePreview();
  const target = announceTarget();
  try {
    const preview = await api("/api/v1/admin/announcements/preview", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(target),
    });
    announce.previewed = JSON.stringify(target);
    const where = preview.groupName ? `그룹 "${preview.groupName}"` : TARGET_LABELS[preview.targetType];
    let text = `${where} · 수신 회원 ${num(preview.recipientCount)}명 · 푸시 받을 기기 ${num(preview.tokenCount)}대`;
    if (preview.quietHours) text += " · 지금은 야간이라 '야간 발송 허용'을 켜야 보낼 수 있어요.";
    $("#announce-preview-result").textContent = text;
    $("#announce-send").disabled = !canWrite() || preview.recipientCount === 0;
  } catch (error) {
    $("#announce-preview-result").textContent = error.message;
  }
}

async function sendAnnouncement(event) {
  event.preventDefault();
  if (announce.sending) return;
  const form = $("#announce-form");
  const target = announceTarget();
  if (announce.previewed !== JSON.stringify(target)) {
    message("#announce-message", "대상이 바뀌었어요. '대상 확인'을 다시 눌러주세요.", true);
    return;
  }
  const title = form.elements.title.value.trim();
  const content = form.elements.content.value.trim();
  if (!title || !content) {
    message("#announce-message", "제목과 내용을 입력해주세요.", true);
    return;
  }
  if (!window.confirm(`${$("#announce-preview-result").textContent}\n\n"${title}"\n${content}\n\n이대로 보낼까요? 보낸 푸시는 취소할 수 없어요.`)) return;
  announce.sending = true;
  announce.key ??= crypto.randomUUID();
  $("#announce-send").disabled = true;
  try {
    const result = await api("/api/v1/admin/announcements", {
      method: "POST",
      headers: { "Content-Type": "application/json", "Idempotency-Key": announce.key },
      body: JSON.stringify({ ...target, title, content, allowQuietHours: form.elements.allowQuietHours.checked }),
    });
    message("#announce-message", `공지를 보냈어요. 수신 회원 ${num(result.recipientCount)}명.`);
    announce.key = null;
    form.reset();
    syncAnnounceTarget();
    resetAnnouncePreview();
    loadAnnouncements(true);
    setTimeout(() => loadAnnouncements(true), 3000);
  } catch (error) {
    message("#announce-message", error.message, true);
    $("#announce-send").disabled = false;
  } finally {
    announce.sending = false;
  }
}

function syncAnnounceTarget() {
  const type = $("#announce-form").elements.targetType.value;
  document.querySelectorAll("#announce-form [data-target]").forEach((field) => {
    field.hidden = field.dataset.target !== type;
  });
}

async function loadAnnouncements(reset) {
  if (announce.loading && !reset) return;
  const generation = reset ? ++announce.generation : announce.generation;
  announce.loading = true;
  if (reset) announce.cursor = null;
  const params = new URLSearchParams({ size: "20" });
  if (announce.cursor) params.set("cursor", announce.cursor);
  try {
    const page = await api(`/api/v1/admin/announcements?${params}`);
    if (generation !== announce.generation) return;
    if (reset) $("#announce-rows").replaceChildren();
    page.items.forEach((item) => {
      const row = el("tr");
      const text = el("td");
      text.append(el("strong", null, item.title), el("div", "muted", item.content));
      const target = item.targetType === "ALL" ? "전체" : `${TARGET_LABELS[item.targetType]} ${item.targetDetail ?? ""}`;
      const [label, tone] = SEND_STATUS[item.status] ?? [item.status, ""];
      const state = el("td");
      state.append(chip(label, tone));
      if (item.errorMessage) state.append(el("div", "muted", item.errorMessage));
      const devices = item.invalidTokenCount ? `${num(item.tokenCount)} (만료 ${num(item.invalidTokenCount)})` : num(item.tokenCount);
      row.append(el("td", null, fmt(item.createdAt)), text, el("td", null, target), el("td", null, num(item.recipientCount)),
        el("td", null, devices), state, el("td", null, item.createdBy));
      $("#announce-rows").append(row);
    });
    announce.cursor = page.nextCursor;
    $("#announce-more").hidden = !page.hasMore;
  } catch (error) {
    if (generation === announce.generation) message("#announce-message", error.message, true);
  } finally {
    if (generation === announce.generation) announce.loading = false;
  }
}

/* ---------- 통계 ---------- */
let statsLoading = false;

/* ---------- 공지사항 ---------- */
const notices = { cursor: null, loading: false, generation: 0, editing: null, saving: false };

function resetNoticeForm() {
  notices.editing = null;
  $("#notice-form").reset();
  $("#notice-submit").textContent = "등록";
  $("#notice-cancel").hidden = true;
  $("#notice-editing").textContent = "";
}

function editNotice(item) {
  notices.editing = item.id;
  const form = $("#notice-form");
  form.elements.title.value = item.title;
  form.elements.content.value = item.content;
  $("#notice-submit").textContent = "수정 저장";
  $("#notice-cancel").hidden = false;
  $("#notice-editing").textContent = `"${item.title}" 수정 중`;
  form.scrollIntoView({ behavior: "smooth", block: "start" });
}

async function saveNotice(event) {
  event.preventDefault();
  if (notices.saving) return;
  const form = $("#notice-form");
  const title = form.elements.title.value.trim();
  const content = form.elements.content.value.trim();
  if (!title || !content) {
    message("#notice-message", "제목과 내용을 입력해주세요.", true);
    return;
  }
  const editing = notices.editing;
  if (!window.confirm(editing ? "이 공지사항을 수정할까요? 앱에 바로 반영돼요." : "이 공지사항을 등록할까요? 앱에 바로 보여요.")) return;
  notices.saving = true;
  $("#notice-submit").disabled = true;
  try {
    await api(editing ? `/api/v1/admin/notices/${editing}` : "/api/v1/admin/notices", {
      method: editing ? "PUT" : "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ title, content }),
    });
    message("#notice-message", editing ? "공지사항을 수정했어요." : "공지사항을 등록했어요.");
    resetNoticeForm();
    loadNotices(true);
  } catch (error) {
    message("#notice-message", error.message, true);
  } finally {
    notices.saving = false;
    $("#notice-submit").disabled = !canWrite();
  }
}

async function deleteNotice(item) {
  if (!window.confirm(`"${item.title}" 공지사항을 삭제할까요? 앱에서 바로 사라져요.`)) return;
  try {
    await api(`/api/v1/admin/notices/${item.id}`, { method: "DELETE" });
    if (notices.editing === item.id) resetNoticeForm();
    message("#notice-message", "공지사항을 삭제했어요.");
    loadNotices(true);
  } catch (error) {
    message("#notice-message", error.message, true);
  }
}

async function loadNotices(reset) {
  if (notices.loading && !reset) return;
  const generation = reset ? ++notices.generation : notices.generation;
  notices.loading = true;
  if (reset) notices.cursor = null;
  const params = new URLSearchParams({ size: "20" });
  if (notices.cursor) params.set("cursor", notices.cursor);
  try {
    const page = await api(`/api/v1/admin/notices?${params}`);
    if (generation !== notices.generation) return;
    if (reset) $("#notice-rows").replaceChildren();
    page.items.forEach((item) => {
      const row = el("tr");
      const text = el("td");
      const body = el("div", "muted notice-content", item.content);
      text.append(el("strong", null, item.title), body);
      const actions = el("td", "row-actions");
      if (canWrite()) {
        const edit = el("button", "secondary-button", "수정");
        edit.type = "button";
        edit.addEventListener("click", () => editNotice(item));
        const remove = el("button", "danger-button", "삭제");
        remove.type = "button";
        remove.addEventListener("click", () => deleteNotice(item));
        actions.append(edit, remove);
      }
      const updated = item.updatedBy ? `${fmt(item.updatedAt)} · ${item.updatedBy}` : "-";
      row.append(el("td", null, fmt(item.publishedAt)), text, el("td", null, item.createdBy),
        el("td", "muted", updated), actions);
      $("#notice-rows").append(row);
    });
    if (reset && page.items.length === 0) {
      const row = el("tr");
      const cell = el("td", "muted", "게시 중인 공지사항이 없어요.");
      cell.colSpan = 5;
      row.append(cell);
      $("#notice-rows").append(row);
    }
    notices.cursor = page.nextCursor;
    $("#notice-more").hidden = !page.hasMore;
  } catch (error) {
    if (generation === notices.generation) message("#notice-message", error.message, true);
  } finally {
    if (generation === notices.generation) notices.loading = false;
  }
}

/* ---------- 의견함 ---------- */
const feedbacks = { cursor: null, loading: false, generation: 0 };
const FEEDBACK_LABELS = {
  IMPROVEMENT: ["개선", ""],
  FEATURE_REQUEST: ["기능 제안", "ok"],
  BUG: ["오류", "warn"],
  OTHER: ["기타", "off"],
};

async function loadFeedbacks(reset) {
  if (feedbacks.loading && !reset) return;
  const generation = reset ? ++feedbacks.generation : feedbacks.generation;
  feedbacks.loading = true;
  if (reset) feedbacks.cursor = null;
  const params = new URLSearchParams({ size: "30" });
  const type = $("#feedback-filters").elements.type.value;
  if (type) params.set("type", type);
  if (feedbacks.cursor) params.set("cursor", feedbacks.cursor);
  try {
    const page = await api(`/api/v1/admin/feedbacks?${params}`);
    if (generation !== feedbacks.generation) return;
    if (reset) $("#feedback-rows").replaceChildren();
    page.items.forEach((item) => {
      const row = el("tr");
      const [label, tone] = FEEDBACK_LABELS[item.feedbackType] ?? [item.feedbackType, ""];
      const kind = el("td");
      kind.append(chip(label, tone));
      const member = el("td");
      member.append(el("div", null, item.memberWithdrawn ? "탈퇴한 회원" : item.nickname ?? "-"),
        el("div", "muted", item.memberId));
      row.append(el("td", null, fmt(item.createdAt)), kind, el("td", "notice-content", item.content), member);
      $("#feedback-rows").append(row);
    });
    if (reset && page.items.length === 0) {
      const row = el("tr");
      const cell = el("td", "muted", "들어온 의견이 없어요.");
      cell.colSpan = 4;
      row.append(cell);
      $("#feedback-rows").append(row);
    }
    feedbacks.cursor = page.nextCursor;
    $("#feedback-more").hidden = !page.hasMore;
  } catch (error) {
    if (generation === feedbacks.generation) message("#feedback-message", error.message, true);
  } finally {
    if (generation === feedbacks.generation) feedbacks.loading = false;
  }
}

function pct(value) {
  return value === null || value === undefined ? "" : `${value}%`;
}

function heat(value) {
  if (value === null || value === undefined) return "";
  const alpha = Math.min(0.85, 0.08 + value / 100);
  return `rgba(110, 124, 255, ${alpha.toFixed(2)})`;
}

async function loadStats() {
  if (statsLoading) return;
  statsLoading = true;
  message("#stats-message", "지표를 계산하고 있어요.");
  try {
    const stats = await api("/api/v1/admin/stats?weeks=8");
    $("#s-dau").textContent = num(stats.active.dau);
    $("#s-wau").textContent = num(stats.active.wau);
    $("#s-mau").textContent = num(stats.active.mau);
    $("#s-stick").textContent = `${stats.active.stickinessPercent}%`;

    const max = Math.max(1, ...stats.dailyActive.map((d) => d.count));
    $("#s-daily").replaceChildren(...stats.dailyActive.map((d, index) => {
      const bar = el("div", index === stats.dailyActive.length - 1 ? "bar today" : "bar");
      const fill = el("i");
      fill.style.height = `${(d.count / max) * 100}%`;
      bar.title = `${d.date} · ${d.count}명`;
      bar.append(el("b", null, d.count || ""), fill);
      if (index % 5 === 0 || index === stats.dailyActive.length - 1) bar.append(el("span", null, d.date.slice(5)));
      return bar;
    }));

    const f = stats.funnel;
    $("#s-funnel-since").textContent = `· ${f.since} 이후 가입자`;
    const steps = [
      ["가입", f.signedUp],
      ["프로필 입력", f.profileCompleted],
      ["그룹 참여", f.joinedGroup],
      ["첫 기록", f.firstRecord],
      ["최근 7일 활동", f.activeLast7Days],
    ];
    $("#s-funnel").replaceChildren(...steps.map(([label, value]) => {
      const row = el("div", "funnel-row");
      const track = el("div", "funnel-track");
      const fill = el("i");
      const ratio = f.signedUp ? (value / f.signedUp) * 100 : 0;
      fill.style.width = `${ratio}%`;
      track.append(fill);
      row.append(el("span", null, label), track, el("strong", null, `${num(value)}명 (${Math.round(ratio)}%)`));
      return row;
    }));

    const weeks = stats.cohorts[0]?.retentionPercent.length ?? 0;
    $("#s-cohort-head").replaceChildren(el("th", null, "가입 주"), el("th", null, "가입자"),
      ...Array.from({ length: weeks }, (_, k) => el("th", null, `${k}주차`)));
    $("#s-cohort-rows").replaceChildren(...stats.cohorts.slice().reverse().map((cohort) => {
      const row = el("tr");
      row.append(el("td", null, cohort.weekStart), el("td", null, num(cohort.size)));
      cohort.retentionPercent.forEach((value) => {
        const cell = el("td", "cell", pct(value));
        cell.style.background = heat(value);
        if (value !== null && value >= 45) cell.style.color = "white";
        row.append(cell);
      });
      return row;
    }));
    message("#stats-message");
  } catch (error) {
    message("#stats-message", error.message, true);
  } finally {
    statsLoading = false;
  }
}

/* ---------- 작업 이력 ---------- */
const audit = { cursor: null, loading: false, generation: 0 };

async function loadAudit(reset) {
  if (audit.loading && !reset) return;
  const generation = reset ? ++audit.generation : audit.generation;
  audit.loading = true;
  if (reset) {
    audit.cursor = null;
    $("#audit-rows").replaceChildren();
  }
  const params = new URLSearchParams({ size: "50" });
  const actor = $("#audit-filters").elements.actor.value.trim();
  if (actor) params.set("actor", actor);
  if (audit.cursor) params.set("cursor", audit.cursor);
  message("#audit-message", "작업 이력을 불러오고 있어요.");
  try {
    const page = await api(`/api/v1/admin/audit-logs?${params}`);
    if (generation !== audit.generation) return;
    page.items.forEach((item) => {
      const row = el("tr");
      const ok = item.status < 400;
      const result = el("td");
      result.append(chip(String(item.status), ok ? "ok" : "warn"));
      const path = el("td");
      path.append(el("code", null, item.path));
      row.append(el("td", null, fmt(item.createdAt)), el("td", null, item.actor), el("td", null, item.method), path, result);
      $("#audit-rows").append(row);
    });
    audit.cursor = page.nextCursor;
    $("#audit-more").hidden = !page.hasMore;
    message("#audit-message", $("#audit-rows").children.length ? "" : "기록된 관리자 활동이 없어요.");
  } catch (error) {
    if (generation === audit.generation) message("#audit-message", error.message, true);
  } finally {
    if (generation === audit.generation) audit.loading = false;
  }
}

/* ---------- 공통 ---------- */
const LOADERS = {
  members: () => {
    loadMemberSummary();
    loadMembers(true);
  },
  groups: () => showGroups(),
  reports: () => {
    loadReportSummary();
    loadReports(true);
  },
  announcements: () => {
    syncAnnounceTarget();
    if (!canWrite()) message("#announce-message", "조회 전용 권한이라 공지를 보낼 수 없어요.");
    loadAnnouncements(true);
  },
  notices: () => {
    $("#notice-submit").disabled = !canWrite();
    if (!canWrite()) message("#notice-message", "조회 전용 권한이라 공지사항을 쓸 수 없어요.");
    loadNotices(true);
  },
  feedbacks: () => loadFeedbacks(true),
  stats: () => loadStats(),
  audit: () => loadAudit(true),
};

function show(view) {
  document.querySelectorAll("[data-panel]").forEach((panel) => {
    panel.hidden = panel.dataset.panel !== view;
  });
  document.querySelectorAll("#ops-nav [data-view]").forEach((link) => {
    const active = link.dataset.view === view;
    link.classList.toggle("selected", active);
    if (active) link.setAttribute("aria-current", "page");
    else link.removeAttribute("aria-current");
  });
  $("#crumb").textContent = VIEWS[view].title;
  document.title = `${VIEWS[view].title} · 모디 운영 콘솔`;
  LOADERS[view]();
}

$("#member-filters").addEventListener("submit", (event) => {
  event.preventDefault();
  loadMembers(true);
});
$("#member-filters").addEventListener("change", (event) => {
  if (event.target.tagName === "SELECT") loadMembers(true);
});
$("#member-more").addEventListener("click", () => loadMembers(false));
document.querySelectorAll("#report-tabs [data-state]").forEach((tab) =>
  tab.addEventListener("click", () => {
    reports.state = tab.dataset.state;
    document.querySelectorAll("#report-tabs [data-state]").forEach((other) => {
      const active = other === tab;
      other.classList.toggle("active", active);
      other.setAttribute("aria-pressed", String(active));
    });
    message("#report-message");
    loadReports(true);
  }),
);
$("#report-more").addEventListener("click", () => loadReports(false));
function selectReportKind(kind) {
  reports.kind = kind;
  document.querySelectorAll("#report-kinds [data-kind]").forEach((other) => {
    const active = other.dataset.kind === kind;
    other.classList.toggle("active", active);
    other.setAttribute("aria-pressed", String(active));
  });
  $("#report-intro").textContent = reports.kind === "comments"
    ? "신고된 댓글을 확인하고 숨기거나 기각해요. 숨기면 그 댓글만 삭제돼요."
    : "신고된 기록을 확인하고 숨기거나 기각해요. 숨기면 기록과 댓글, 그룹 공유가 함께 삭제돼요.";
}
document.querySelectorAll("#report-kinds [data-kind]").forEach((tab) =>
  tab.addEventListener("click", () => {
    selectReportKind(tab.dataset.kind);
    message("#report-message");
    loadReportSummary();
    loadReports(true);
  }),
);
// Slack 신고 알림의 "콘솔에서 보기"는 /admin/reports?kind=comments 처럼 탭을 지정해 연다(LLD-0040).
if (new URLSearchParams(location.search).get("kind") === "comments") selectReportKind("comments");
$("#group-filters").addEventListener("submit", (event) => {
  event.preventDefault();
  loadGroups(true);
});
$("#group-more").addEventListener("click", () => loadGroups(false));
$("#group-back").addEventListener("click", (event) => {
  event.preventDefault();
  history.pushState(null, "", "/admin/groups");
  showGroups();
});
window.addEventListener("popstate", () => {
  if (currentView() === "groups") showGroups();
});
$("#announce-form").elements.targetType.addEventListener("change", () => {
  syncAnnounceTarget();
  resetAnnouncePreview();
});
$("#announce-form").addEventListener("input", (event) => {
  if (["groupId", "memberIds"].includes(event.target.name)) resetAnnouncePreview();
});
$("#announce-preview").addEventListener("click", previewAnnouncement);
$("#announce-form").addEventListener("submit", sendAnnouncement);
$("#announce-more").addEventListener("click", () => loadAnnouncements(false));
$("#notice-form").addEventListener("submit", saveNotice);
$("#notice-cancel").addEventListener("click", resetNoticeForm);
$("#notice-more").addEventListener("click", () => loadNotices(false));
$("#feedback-filters").addEventListener("change", () => loadFeedbacks(true));
$("#feedback-filters").addEventListener("submit", (event) => {
  event.preventDefault();
  loadFeedbacks(true);
});
$("#feedback-more").addEventListener("click", () => loadFeedbacks(false));
$("#stats-refresh").addEventListener("click", loadStats);
$("#audit-filters").addEventListener("submit", (event) => {
  event.preventDefault();
  loadAudit(true);
});
$("#audit-more").addEventListener("click", () => loadAudit(false));
document.querySelectorAll("dialog [data-close]").forEach((button) =>
  button.addEventListener("click", () => button.closest("dialog").close()),
);
$("#logout").addEventListener("click", async () => {
  try {
    await api("/api/v1/admin/auth/logout", { method: "POST" });
  } finally {
    location.assign("/admin");
  }
});

async function init() {
  config = await api("/api/v1/admin/auth/config");
  const env = config.environment === "prod" ? "운영" : config.environment === "dev" ? "개발" : "로컬";
  document.querySelectorAll("[data-env]").forEach((badge) => {
    badge.textContent = env;
    badge.classList.toggle("prod", config.environment === "prod");
  });
  $("#sidebar-environment").textContent = `${env} 환경`;
  try {
    admin = await api("/api/v1/admin/auth/me");
  } catch (error) {
    if ([401, 403].includes(error.status)) {
      location.assign(`/admin?next=${encodeURIComponent(location.pathname)}`);
      return;
    }
    throw error;
  }
  $("#account-email").textContent = admin.email;
  $("#audit-nav").style.display = admin.canViewAudit ? "" : "none";
  $("#workspace").hidden = false;
  show(currentView());
}

init().catch((error) => {
  document.body.prepend(el("p", "message error", error.message));
});

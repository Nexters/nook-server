export type Draft = {
  name: string;
  title: string;
  body: string;
  active: boolean;
  inputs: Record<string, string>;
  testNickname: string;
  audience: "ALL" | "RECAP";
  destination: "APP" | "RECAP";
};

export const blank: Draft = {
  name: "",
  title: "",
  body: "",
  inputs: {},
  testNickname: "",
  active: true,
  audience: "ALL",
  destination: "APP",
};
export const examples: Record<string, Draft> = {
  maintenance: {
    ...blank,
    name: "서비스 점검 안내",
    title: "{{nickname}}님, 누크 점검 일정을 알려드려요",
    body: "{{input:점검 시간}}에는 잠시 장소를 저장할 수 없어요.",
  },
  update: {
    ...blank,
    name: "업데이트 안내",
    title: "누크에 새 기능이 생겼어요",
    body: "{{nickname}}님, 앱을 업데이트하고 {{input:새 기능}}을 만나보세요.",
  },
  recap: {
    ...blank,
    name: "2026 연말결산",
    title: "{{nickname}}의 누크 연말결산이 도착했어요",
    body: "올해 저장한 {{placeCount}}곳을 돌아보세요.",
    audience: "RECAP",
    destination: "RECAP",
  },
};
export const audienceName = (d: Draft) =>
  d.audience === "RECAP"
    ? "2026 연말결산 대상 회원"
    : "푸시 알림을 켠 모든 회원";
export const destinationName = (d: Draft) =>
  d.destination === "RECAP" ? "2026 연말결산 열기" : "누크 앱 열기";
export const labels: Record<string, string> = {
  nickname: "닉네임",
  year: "결산 연도",
  placeCount: "저장한 장소 수",
  postCount: "저장한 게시글 수",
  archiveCount: "아카이브 수",
  eventName: "이벤트명",
  endDate: "종료일",
};
export const sample: Record<string, string> = {
  nickname: "기준",
  year: "2026",
  placeCount: "32",
  postCount: "48",
  archiveCount: "5",
};
export const recapFields = ["placeCount", "postCount", "archiveCount", "year"];
export const common = ["eventName", "endDate"];
export const fieldName = (key: string) =>
  key.startsWith("input:") ? key.slice(6) : labels[key];
export const token = (key: string) => "{{" + key + "}}";
export const fieldPattern = /^[가-힣A-Za-z0-9][가-힣A-Za-z0-9 _-]{0,23}$/;
const tag = /\{\{([^{}]+)}}/g;
const isCustom = (k: string) =>
  k.startsWith("input:") && fieldPattern.test(k.slice(6));
export const display = (text: string) =>
  text.replace(tag, (raw, k: string) =>
    isCustom(k)
      ? token("입력:" + fieldName(k))
      : Object.hasOwn(labels, k)
        ? token(labels[k])
        : raw,
  );
export const encode = (text: string) =>
  text.replace(tag, (raw, k: string) => {
    if (k.startsWith("입력:")) return token("input:" + k.slice(3));
    const key = Object.keys(labels).find((id) => labels[id] === k);
    return key ? token(key) : raw;
  });
export function details(d: Draft) {
  const text = d.title + "\n" + d.body;
  const keys = Array.from(new Set(Array.from(text.matchAll(tag), (m) => m[1])));
  const required = keys.filter((k) => common.includes(k) || isCustom(k));
  const invalid =
    /[{}]/.test(text.replace(tag, "")) ||
    keys.some((k) => !Object.hasOwn(labels, k) && !isCustom(k));
  const incompatible =
    d.audience === "ALL" && keys.some((k) => recapFields.includes(k));
  return { keys, required, invalid, incompatible };
}
export const previewText = (text: string, d: Draft) =>
  text.replace(tag, (raw, k: string) => {
    if (Object.hasOwn(sample, k)) return sample[k];
    if (common.includes(k) || isCustom(k))
      return d.inputs[k]?.trim() ? d.inputs[k] : "[" + fieldName(k) + "]";
    return raw;
  });

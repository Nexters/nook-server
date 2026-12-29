import { useEffect, useRef, useState } from "react";
import {
  Alert,
  Box,
  Button,
  Card,
  CardActionArea,
  Chip,
  Checkbox,
  CircularProgress,
  Dialog,
  DialogTitle,
  DialogContent,
  DialogActions,
  Divider,
  FormControlLabel,
  MenuItem,
  Stack,
  Switch,
  Tab,
  Tabs,
  TextField,
  Typography,
} from "@mui/material";
import Notifications from "@mui/icons-material/Notifications";
import { Link, useSearchParams } from "react-router-dom";
import { api } from "./api";

import {
  audienceName,
  blank,
  common,
  details,
  destinationName,
  display,
  encode,
  examples,
  fieldName,
  fieldPattern,
  labels,
  previewText,
  recapFields,
  sample,
  token,
  type Draft,
} from "./pushMessage";
export const isLivePush = window.location.hostname === "admin.everynook.co.kr";
const environmentLabel = isLivePush ? "운영 환경" : "개발 환경";

type Template = { id: number | null; draft: Draft };
type Review = { members: number; devices: number; key: string; time: number };
type Campaign = {
  id: number;
  request: { draft: Draft; review: Review };
  actor: string;
  status: string;
  createdAt: string;
  accepted: number;
  failed: number;
};
const post = <T,>(path: string, data: unknown) =>
  api<T>("/push/" + path, { method: "POST", body: JSON.stringify(data) });
const message = (e: unknown) =>
  e instanceof Error ? e.message : "요청에 실패했습니다.";
const panel = { p: { xs: 2, md: 3 }, minWidth: 0, overflowWrap: "anywhere" };
function Preview({ draft }: { draft: Draft }) {
  const render = (text: string) => previewText(text, draft);
  const { keys, required } = details(draft);
  const samples = keys
    .filter((k) => Object.hasOwn(sample, k))
    .map((k) => fieldName(k) + " " + sample[k]);
  return (
    <Stack spacing={1.5}>
      <Typography variant="subtitle1">받는 사람에게 보이는 알림</Typography>
      <Box sx={{ bgcolor: "primary.light", p: 2, borderRadius: 1 }}>
        <Card
          variant="outlined"
          sx={{ p: 2, whiteSpace: "pre-wrap", overflowWrap: "anywhere" }}
        >
          <Stack
            direction="row"
            spacing={1}
            sx={{ alignItems: "center", mb: 1 }}
          >
            <Notifications color="primary" fontSize="small" />
            <b>누크</b>
            <Typography variant="body2" color="text.secondary">
              지금
            </Typography>
          </Stack>
          <Typography sx={{ fontWeight: 800 }}>
            {draft.testNickname ? "[테스트] " : ""}
            {render(draft.title) || "제목을 입력하세요"}
          </Typography>
          <Typography>{render(draft.body) || "본문을 입력하세요"}</Typography>
        </Card>
      </Box>
      {samples.length > 0 && (
        <Typography variant="body2" color="text.secondary">
          예시로 사용한 정보 · {samples.join(" / ")}
        </Typography>
      )}
      {required.some((k) => !draft.inputs[k]?.trim()) && (
        <Typography color="text.secondary">
          대괄호 안에는 발송 전에 입력한 내용이 들어갑니다.
        </Typography>
      )}
      <Divider />
      <Stack spacing={0.5}>
        <Typography variant="subtitle2">알림을 누르면</Typography>
        <Typography>
          {draft.destination === "RECAP"
            ? "받는 사람의 2026 연말결산이 열립니다."
            : "누크 앱이 열립니다. 특정 화면으로 이동하지 않습니다."}
        </Typography>
      </Stack>
    </Stack>
  );
}

function History() {
  const [rows, setRows] = useState<Campaign[]>();
  const [error, setError] = useState("");
  useEffect(() => {
    let stopped = false;
    let timer: number;
    async function load() {
      try {
        const data = await api<Campaign[]>("/push/campaigns");
        if (stopped) return;
        setRows(data);
        if (data.some((c) => ["RUNNING", "QUEUED"].includes(c.status)))
          timer = window.setTimeout(load, 5000);
      } catch (e) {
        if (!stopped) setError(message(e));
      }
    }
    load();
    return () => {
      stopped = true;
      clearTimeout(timer);
    };
  }, []);
  const states: Record<string, string> = {
    QUEUED: "대기",
    RUNNING: "발송 중",
    DONE: "처리 완료",
    FAILED: "오류로 중단",
    CHANGED: "검토 만료 또는 대상 변경",
  };
  if (error) return <Alert severity="error">{error}</Alert>;
  if (!rows) return <CircularProgress />;
  return (
    <Stack spacing={2}>
      <Typography color="text.secondary">
        최근 100건을 보여줍니다. ‘접수’는 알림 서비스가 발송 요청을 받았다는
        뜻입니다. 실제로 읽었는지는 알 수 없습니다.
      </Typography>
      {!rows.length && <Card sx={panel}>아직 발송 이력이 없습니다.</Card>}
      {rows.map((c) => {
        const { draft: d, review: r } = c.request;
        return (
          <Card key={c.id} sx={panel}>
            <Stack spacing={1}>
              <Stack
                direction="row"
                spacing={1}
                sx={{ alignItems: "center", flexWrap: "wrap" }}
              >
                <Chip
                  label={
                    d.testNickname
                      ? "테스트 · " + d.testNickname
                      : audienceName(d)
                  }
                  size="small"
                />
                <Typography variant="h6">{d.name}</Typography>
                <Chip
                  size="small"
                  label={states[c.status]}
                  color={
                    c.failed || ["CHANGED", "FAILED"].includes(c.status)
                      ? "warning"
                      : "default"
                  }
                />
              </Stack>
              <Typography>
                {r.members}명 · {r.devices}대 중 접수 {c.accepted}대 / 실패{" "}
                {c.failed}대
              </Typography>
              <Typography color="text.secondary">
                {new Date(c.createdAt).toLocaleString("ko-KR")} · {c.actor}
              </Typography>
              <Typography>{destinationName(d)}</Typography>
              <details>
                <summary style={{ cursor: "pointer" }}>
                  발송 문구와 입력값
                </summary>
                <Typography sx={{ fontWeight: 700 }}>
                  {display(d.title)}
                </Typography>
                <Typography sx={{ whiteSpace: "pre-wrap" }}>
                  {display(d.body)}
                </Typography>
                {Object.entries(d.inputs).map(([k, v]) => (
                  <div key={k}>
                    {fieldName(k)} · {v}
                  </div>
                ))}
              </details>
            </Stack>
          </Card>
        );
      })}
    </Stack>
  );
}

export function PushPage({ templates = false }: { templates?: boolean }) {
  const [params, setParams] = useSearchParams();
  const history = !templates && params.get("tab") === "history";
  const [items, setItems] = useState<Template[]>();
  const [edit, setEdit] = useState<Template | null>(null);
  const [selected, setSelected] = useState("custom");
  const [draft, setDraft] = useState(blank);
  const [custom, setCustom] = useState("");
  const [adding, setAdding] = useState(false);
  const [nickname, setNickname] = useState("");
  const [agree, setAgree] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [confirm, setConfirm] = useState<{ draft: Draft; review: Review }>();
  const heading = useRef<HTMLInputElement>(null),
    body = useRef<HTMLInputElement>(null);
  const [focus, setFocus] = useState<"title" | "body">("title");
  async function load() {
    const rows = await api<Template[]>("/push/templates");
    setItems(rows);
    const choice = rows.find(
      (t) => String(t.id) === params.get("template") && t.draft.active,
    );
    if (choice && !templates) {
      setDraft(choice.draft);
      setSelected(String(choice.id));
    }
  }
  useEffect(() => {
    load().catch((e) => setError(message(e)));
  }, [templates]);
  function open(t: Template) {
    setAdding(false);
    setCustom("");
    setEdit(t);
    setDraft(t.draft);
    setError("");
    setNotice("");
    setFocus("title");
    window.scrollTo(0, 0);
  }
  async function run(action: () => Promise<void>) {
    if (busy) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await action();
    } catch (e) {
      setError(message(e));
    } finally {
      setBusy(false);
    }
  }
  function insert(key: string) {
    const field = focus,
      el = field === "title" ? heading.current : body.current;
    const current = display(draft[field]);
    const tag = display(token(key));
    const start = el?.selectionStart ?? current.length,
      end = el?.selectionEnd ?? start;
    update(field, encode(current.slice(0, start) + tag + current.slice(end)));
    requestAnimationFrame(() => {
      el?.focus();
      el?.setSelectionRange(start + tag.length, start + tag.length);
    });
  }
  function update(field: keyof Draft, value: string | boolean) {
    setDraft({ ...draft, [field]: value });
    setError("");
    setNotice("");
  }
  const { required, invalid, incompatible } = details(draft);
  const missingInput = required.find((k) => !draft.inputs[k]?.trim());
  const problem = invalid
    ? "중괄호 안의 항목을 확인하세요. 아래 버튼으로 다시 넣을 수 있어요."
    : incompatible
      ? "일반 공지에는 결산 정보를 넣을 수 없습니다. 결산 항목을 지우거나 받는 사람을 변경하세요."
      : draft.name.length > 80
        ? "관리용 이름은 80자까지 입력할 수 있어요."
        : draft.title.length > 80 || draft.body.length > 300
          ? "제목은 80자, 본문은 300자까지 입력할 수 있어요."
          : "";
  const missing =
    !!problem ||
    !draft.name.trim() ||
    !draft.title.trim() ||
    !draft.body.trim() ||
    (!templates && !!missingInput);
  function choose(id: string) {
    setSelected(id);
    setDraft(
      items?.find((t) => String(t.id) === id)?.draft ?? examples[id] ?? blank,
    );
    setFocus("title");
    setCustom("");
    setAdding(false);
    setError("");
    setNotice("");
  }
  function review(test: boolean) {
    run(async () => {
      const data = {
        ...draft,
        inputs: Object.fromEntries(required.map((k) => [k, draft.inputs[k]])),
        testNickname: test ? nickname.trim() : "",
      };
      const result = await post<Review>("review", data);
      setAgree(false);
      setConfirm({ draft: data, review: result });
    });
  }
  const listing = templates && !edit;
  return (
    <Stack
      spacing={2.5}
      sx={{
        py: 3,
        px: { xs: 1, md: 3 },
        maxWidth: 1180,
        mx: "auto",
        width: "100%",
      }}
    >
      <Stack
        direction="row"
        sx={{
          alignItems: "center",
          justifyContent: "space-between",
          gap: 1,
          flexWrap: "wrap",
        }}
      >
        <Stack direction="row" spacing={1} sx={{ alignItems: "center" }}>
          <Typography variant="h4">
            {templates
              ? edit
                ? edit.id
                  ? "템플릿 수정"
                  : "새 템플릿"
                : "푸시 템플릿"
              : "푸시 발송"}
          </Typography>
          <Chip
            size="small"
            label={environmentLabel}
            color={isLivePush ? "error" : "info"}
            variant="outlined"
          />
        </Stack>
        {listing ? (
          <Button
            variant="contained"
            onClick={() => open({ id: null, draft: blank })}
          >
            + 새 템플릿
          </Button>
        ) : templates ? (
          <Button
            disabled={busy}
            onClick={() => {
              setEdit(null);
              setError("");
            }}
          >
            목록으로
          </Button>
        ) : (
          <Button component={Link} to="/push-templates">
            템플릿 관리
          </Button>
        )}
      </Stack>
      {!templates && (
        <Tabs
          value={history ? 1 : 0}
          onChange={(_, v) => {
            setParams(v ? { tab: "history" } : {});
            setError("");
            setNotice("");
          }}
        >
          <Tab label="새 발송" />
          <Tab label="발송 이력" />
        </Tabs>
      )}
      {error && <Alert severity="error">{error}</Alert>}
      {notice && <Alert severity="success">{notice}</Alert>}
      {history ? (
        <History />
      ) : !items ? (
        !error ? (
          <CircularProgress />
        ) : (
          <Button onClick={() => run(load)}>다시 불러오기</Button>
        )
      ) : listing ? (
        <Stack spacing={2}>
          <Typography color="text.secondary">
            자주 쓰는 문구를 저장하세요. 발송할 때마다 날짜나 내용을 바꿀 수
            있습니다.
          </Typography>
          {!items.length && (
            <Card sx={panel}>
              <Typography variant="h6">저장한 템플릿이 없습니다.</Typography>
              <Button
                onClick={() => open({ id: null, draft: examples.maintenance })}
              >
                점검 안내 예시로 시작
              </Button>
            </Card>
          )}
          {items.map((t) => (
            <Card key={t.id}>
              <CardActionArea onClick={() => open(t)} sx={panel}>
                <Stack direction="row" spacing={1}>
                  <Chip
                    size="small"
                    label={t.draft.active ? "활성" : "비활성"}
                    color={t.draft.active ? "success" : "default"}
                  />
                  <Typography variant="h6">{t.draft.name}</Typography>
                </Stack>
                <Typography sx={{ mt: 1 }}>{display(t.draft.title)}</Typography>
                <Typography color="text.secondary">
                  {display(t.draft.body)}
                </Typography>
                <Typography
                  variant="body2"
                  sx={{ mt: 2 }}
                  color="text.secondary"
                >
                  {audienceName(t.draft)} · {destinationName(t.draft)}
                </Typography>
              </CardActionArea>
              <Divider />
              <Stack direction="row" sx={{ p: 1, justifyContent: "flex-end" }}>
                <Button
                  onClick={() =>
                    open({
                      id: null,
                      draft: { ...t.draft, name: t.draft.name + " 복사본" },
                    })
                  }
                >
                  복제
                </Button>
                {t.draft.active && (
                  <Button component={Link} to={"/push?template=" + t.id}>
                    이 문구로 작성
                  </Button>
                )}
              </Stack>
            </Card>
          ))}
        </Stack>
      ) : (
        <Box
          sx={{
            display: "grid",
            gridTemplateColumns: {
              xs: "1fr",
              md: "minmax(0,1.4fr) minmax(0,1fr)",
            },
            gap: 2.5,
            alignItems: "start",
          }}
        >
          <Card sx={panel}>
            <Stack
              spacing={2.5}
              component="fieldset"
              disabled={busy}
              sx={{ border: 0, m: 0, p: 0, minWidth: 0 }}
            >
              <Typography variant="h6">
                1. {templates ? "템플릿 설정" : "발송 준비"}
              </Typography>
              {!templates && (
                <TextField
                  select
                  label="어떤 문구로 시작할까요?"
                  value={selected}
                  onChange={(e) => choose(e.target.value)}
                  helperText="저장한 템플릿을 불러와도 원본은 그대로 유지됩니다."
                >
                  <MenuItem value="custom">직접 작성</MenuItem>
                  {items
                    .filter((t) => t.draft.active)
                    .map((t) => (
                      <MenuItem key={t.id} value={String(t.id)}>
                        내 템플릿 · {t.draft.name}
                      </MenuItem>
                    ))}
                  {Object.entries(examples).map(([id, d]) => (
                    <MenuItem key={id} value={id}>
                      예시 · {d.name}
                    </MenuItem>
                  ))}
                </TextField>
              )}
              <TextField
                label={templates ? "템플릿 이름" : "발송 기록에 남길 이름"}
                required
                placeholder="예) 1월 5일 서비스 점검 안내"
                helperText="관리자에게만 보이는 이름입니다."
                value={draft.name}
                onChange={(e) => update("name", e.target.value)}
              />
              <TextField
                select
                label="받는 사람"
                value={draft.audience}
                onChange={(e) => {
                  const recap = e.target.value === "RECAP";
                  setDraft({
                    ...draft,
                    audience: recap ? "RECAP" : "ALL",
                    destination: recap ? "RECAP" : "APP",
                  });
                  setError("");
                }}
                helperText={
                  draft.audience === "ALL"
                    ? "알림을 켜고 기기를 등록한 회원에게 보냅니다. 서비스 안내용으로만 사용하세요."
                    : "장소를 5곳 이상 저장하고 알림을 켠 회원 중, 2026년 결산 알림을 아직 보내지 않은 회원에게 보냅니다."
                }
              >
                <MenuItem value="ALL">푸시 알림을 켠 모든 회원</MenuItem>
                <MenuItem value="RECAP">2026 연말결산 대상 회원</MenuItem>
              </TextField>
              {draft.audience === "RECAP" && (
                <TextField
                  select
                  label="알림을 누르면 어디로 갈까요?"
                  value={draft.destination}
                  onChange={(e) => update("destination", e.target.value)}
                >
                  <MenuItem value="APP">누크 앱 열기</MenuItem>
                  <MenuItem value="RECAP">2026 연말결산 열기</MenuItem>
                </TextField>
              )}
              <Divider />
              <Typography variant="h6">2. 알림 내용</Typography>
              <TextField
                label="제목"
                required
                placeholder="예) 서비스 점검 일정을 알려드려요"
                inputRef={heading}
                value={display(draft.title)}
                onFocus={() => setFocus("title")}
                onChange={(e) => update("title", encode(e.target.value))}
              />
              <TextField
                label="본문"
                required
                multiline
                minRows={2}
                placeholder="예) 오전 9시부터 10분간 장소 저장이 일시 중단됩니다."
                inputRef={body}
                value={display(draft.body)}
                onFocus={() => setFocus("body")}
                onChange={(e) => update("body", encode(e.target.value))}
              />
              {problem && <Alert severity="error">{problem}</Alert>}
              <Stack
                spacing={1.5}
                sx={{ bgcolor: "background.default", p: 2, borderRadius: 1 }}
              >
                <Typography variant="subtitle1">
                  문구에 정보 넣기{" "}
                  <Typography
                    component="span"
                    color="text.secondary"
                    variant="body2"
                  >
                    선택 사항
                  </Typography>
                </Typography>
                <Typography color="text.secondary">
                  제목이나 본문에서 원하는 위치를 클릭한 뒤 아래 항목을
                  선택하세요.
                </Typography>
                <Stack spacing={0.5}>
                  <Typography variant="subtitle2">
                    회원마다 달라지는 정보
                  </Typography>
                  <Typography color="text.secondary">
                    예를 들어 ‘닉네임’을 넣으면 기준님에게는 ‘기준’,
                    지우님에게는 ‘지우’로 보여요.
                  </Typography>
                </Stack>
                <Box sx={{ display: "flex", gap: 1, flexWrap: "wrap" }}>
                  {[
                    "nickname",
                    ...(draft.audience === "RECAP"
                      ? recapFields.filter((k) => k !== "year")
                      : []),
                  ].map((k) => (
                    <Chip
                      key={k}
                      label={"+ " + labels[k]}
                      onClick={() => insert(k)}
                      color="primary"
                      variant="outlined"
                    />
                  ))}
                </Box>
                <Divider />
                <Stack spacing={0.5}>
                  <Typography variant="subtitle2">
                    모두에게 똑같이 보이는 정보
                  </Typography>
                  <Typography color="text.secondary">
                    {templates
                      ? "발송할 때마다 새 값을 입력합니다. 예를 들어 ‘점검 시간’을 만들어 두면 같은 문구를 여러 번 쓸 수 있어요."
                      : "항목을 넣으면 아래에 입력칸이 생깁니다. 한 번 입력한 내용이 모두에게 똑같이 보여요."}
                  </Typography>
                </Stack>
                <Box sx={{ display: "flex", gap: 1, flexWrap: "wrap" }}>
                  {[
                    ...common,
                    ...required.filter((k) => k.startsWith("input:")),
                  ].map((k) => (
                    <Chip
                      key={k}
                      label={"+ " + fieldName(k)}
                      onClick={() => insert(k)}
                      variant="outlined"
                    />
                  ))}
                  <Chip
                    label="+ 직접 만들기"
                    onClick={() => setAdding(true)}
                    color="primary"
                  />
                </Box>
                {adding && (
                  <Stack spacing={1}>
                    <TextField
                      label="새 항목 이름"
                      size="small"
                      autoFocus
                      value={custom}
                      placeholder="예) 점검 시간"
                      onChange={(e) => setCustom(e.target.value)}
                      helperText="한글, 영문, 숫자로 시작하는 24자 이내 이름을 입력하세요."
                    />
                    <Stack direction="row">
                      <Button
                        disabled={
                          !fieldPattern.test(custom.trim()) ||
                          Object.values(labels).includes(custom.trim())
                        }
                        onClick={() => {
                          insert("input:" + custom.trim());
                          setAdding(false);
                          setCustom("");
                        }}
                      >
                        {focus === "title" ? "제목" : "본문"}에 넣기
                      </Button>
                      <Button onClick={() => setAdding(false)}>취소</Button>
                    </Stack>
                    {Object.values(labels).includes(custom.trim()) && (
                      <Typography color="error">
                        이미 있는 항목입니다. 위 버튼을 사용하세요.
                      </Typography>
                    )}
                  </Stack>
                )}
                {draft.audience === "RECAP" && (
                  <Stack
                    direction="row"
                    spacing={1}
                    sx={{ alignItems: "center" }}
                  >
                    <Chip
                      label="+ 결산 연도"
                      variant="outlined"
                      onClick={() => insert("year")}
                    />
                    <Typography variant="body2">
                      모두에게 2026으로 표시됩니다.
                    </Typography>
                  </Stack>
                )}
              </Stack>
              {!templates && required.length > 0 && (
                <>
                  <Typography variant="h6">3. 이번 발송에 넣을 값</Typography>
                  {required.map((k) => (
                    <TextField
                      key={k}
                      required
                      label={fieldName(k)}
                      value={draft.inputs[k] ?? ""}
                      onChange={(e) => {
                        setError("");
                        setDraft({
                          ...draft,
                          inputs: { ...draft.inputs, [k]: e.target.value },
                        });
                      }}
                    />
                  ))}
                </>
              )}
              {templates && (
                <Stack>
                  <FormControlLabel
                    control={
                      <Switch
                        checked={draft.active}
                        onChange={(e) => update("active", e.target.checked)}
                      />
                    }
                    label={
                      draft.active
                        ? "새 발송에서 선택 가능"
                        : "새 발송에서 숨김"
                    }
                  />
                  <Typography color="text.secondary">
                    {draft.active
                      ? "관리자가 새 알림을 작성할 때 이 템플릿을 선택할 수 있습니다."
                      : "기존 발송 기록은 유지됩니다. 다시 켜면 새 알림을 작성할 때 선택할 수 있습니다."}
                  </Typography>
                </Stack>
              )}
            </Stack>
          </Card>
          <Stack
            spacing={2}
            sx={{ position: { md: "sticky" }, top: 72, minWidth: 0 }}
          >
            <Card sx={panel}>
              <Stack spacing={2.5}>
                <Preview draft={draft} />
                {missing && (
                  <Typography color="text.secondary">
                    {!draft.name.trim()
                      ? "이름을 입력한 뒤 제목과 본문을 작성하세요."
                      : !draft.title.trim() || !draft.body.trim()
                        ? "제목과 본문을 입력하세요."
                        : problem ||
                          (missingInput &&
                            fieldName(missingInput) + " 값을 입력하세요.")}
                  </Typography>
                )}
                <Divider />
                {templates ? (
                  <Button
                    disabled={busy || missing}
                    variant="contained"
                    onClick={() =>
                      run(async () => {
                        await post("templates", { id: edit?.id, draft });
                        setItems(undefined);
                        setEdit(null);
                        window.scrollTo(0, 0);
                        setNotice("템플릿을 저장했습니다.");
                        await load();
                      })
                    }
                  >
                    템플릿 저장
                  </Button>
                ) : (
                  <>
                    <Stack spacing={0.5}>
                      <Typography variant="subtitle1">
                        {audienceName(draft)}
                      </Typography>
                      <Typography color="text.secondary">
                        다음 단계에서 인원과 기기 수를 확인합니다. 아직 발송되지
                        않습니다.
                      </Typography>
                    </Stack>
                    <Button
                      variant="contained"
                      disabled={busy || missing}
                      onClick={() => review(false)}
                    >
                      받는 사람 수 확인하기
                    </Button>
                  </>
                )}
              </Stack>
            </Card>
            {!templates && (
              <Card sx={panel}>
                <Stack spacing={2}>
                  <Typography variant="h6">테스트 발송</Typography>
                  <TextField
                    label="테스트 계정 닉네임"
                    disabled={busy}
                    value={nickname}
                    onChange={(e) => setNickname(e.target.value)}
                    helperText="입력한 닉네임의 회원 한 명에게만 [테스트] 표시를 붙여 보냅니다."
                  />
                  <Button
                    variant="outlined"
                    disabled={busy || missing || !nickname.trim()}
                    onClick={() => review(true)}
                  >
                    테스트 기기 수 확인하기
                  </Button>
                </Stack>
              </Card>
            )}
          </Stack>
        </Box>
      )}
      <Dialog
        open={!!confirm}
        fullWidth
        maxWidth="sm"
        onClose={() => !busy && setConfirm(undefined)}
      >
        {confirm && (
          <>
            <DialogTitle>
              {confirm.draft.testNickname
                ? "테스트 알림을 보낼까요?"
                : "이대로 알림을 보낼까요?"}
            </DialogTitle>
            <DialogContent>
              <Stack spacing={2}>
                <Alert
                  severity={
                    confirm.review.devices
                      ? isLivePush
                        ? "error"
                        : "warning"
                      : "info"
                  }
                >
                  {environmentLabel} ·{" "}
                  {confirm.draft.testNickname || audienceName(confirm.draft)} ·{" "}
                  {confirm.review.members}명 / {confirm.review.devices}대<br />
                  {confirm.review.devices
                    ? "발송하면 실제 기기에 알림이 전송되며 취소할 수 없습니다."
                    : "받을 수 있는 기기가 없습니다. 계정의 알림 설정과 대상 조건을 확인하세요."}
                </Alert>
                <Typography>발송 기록 · {confirm.draft.name}</Typography>
                <Preview draft={confirm.draft} />
                {!!confirm.review.devices && !confirm.draft.testNickname && (
                  <FormControlLabel
                    control={
                      <Checkbox
                        checked={agree}
                        disabled={busy}
                        onChange={(e) => setAgree(e.target.checked)}
                      />
                    }
                    label={
                      confirm.review.members +
                      "명에게 실제로 보낼 문구와 대상을 확인했습니다."
                    }
                  />
                )}
                {error && <Alert severity="error">{error}</Alert>}
              </Stack>
            </DialogContent>
            <DialogActions>
              <Button disabled={busy} onClick={() => setConfirm(undefined)}>
                돌아가기
              </Button>
              <Button
                color="error"
                variant="contained"
                disabled={
                  busy ||
                  !confirm.review.devices ||
                  (!confirm.draft.testNickname && !agree)
                }
                onClick={() =>
                  run(async () => {
                    await post("campaigns", confirm);
                    setConfirm(undefined);
                    setParams({ tab: "history" });
                    setNotice(
                      "발송을 접수했습니다. 아래에서 처리 결과를 확인하세요.",
                    );
                  })
                }
              >
                {confirm.review.devices}대에{" "}
                {confirm.draft.testNickname ? "테스트 " : ""}발송
              </Button>
            </DialogActions>
          </>
        )}
      </Dialog>
    </Stack>
  );
}

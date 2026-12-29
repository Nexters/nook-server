import { useEffect, useRef, useState } from "react";
import {
  Alert,
  Box,
  Button,
  Card,
  CardActionArea,
  Chip,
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

type Draft = {
  name: string;
  title: string;
  body: string;
  active: boolean;
  inputs: Record<string, string>;
  testNickname: string;
};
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
const basic: Draft = {
  name: "2026 연말결산",
  title: "{{nickname}}의 누크 연말결산이 도착했어요",
  body: "올해 저장한 장소를 돌아보세요.",
  active: true,
  inputs: {},
  testNickname: "",
};
const blank = { ...basic, name: "", title: "", body: "" };
const labels: Record<string, string> = {
  nickname: "닉네임",
  year: "결산 연도",
  placeCount: "장소 수",
  postCount: "게시글 수",
  archiveCount: "아카이브 수",
  eventName: "이벤트명",
  endDate: "종료일",
};
const samples: Record<string, string> = {
  nickname: "기준",
  year: "2026",
  placeCount: "32",
  postCount: "48",
  archiveCount: "5",
};
const inputKeys = ["eventName", "endDate"];
const post = <T,>(path: string, data: unknown) =>
  api<T>("/push/" + path, { method: "POST", body: JSON.stringify(data) });
const message = (e: unknown) =>
  e instanceof Error ? e.message : "요청에 실패했습니다.";
const token = (key: string) => "{{" + key + "}}";
const panel = { p: { xs: 2, md: 3 }, minWidth: 0, overflowWrap: "anywhere" };
function Preview({ draft }: { draft: Draft }) {
  const values = { ...samples, ...draft.inputs };
  const render = (text: string) =>
    text.replace(
      /\{\{(\w+)\}\}/g,
      (raw, key) => (Object.hasOwn(values, key) && values[key]) || raw,
    );
  return (
    <Stack spacing={1.5}>
      <Typography variant="subtitle1">알림 미리보기</Typography>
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
      <Typography variant="body2" color="text.secondary">
        개인화 값은 예시입니다. 알림을 누르면 내 2026 연말결산이 열립니다.
      </Typography>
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
        어드민에서 요청한 최근 100건 · 기기별 FCM 접수 결과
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
                    d.testNickname ? "테스트 · " + d.testNickname : "리캡 대상"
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
              <details>
                <summary style={{ cursor: "pointer" }}>
                  발송 문구와 입력값
                </summary>
                <Typography sx={{ fontWeight: 700 }}>{d.title}</Typography>
                <Typography sx={{ whiteSpace: "pre-wrap" }}>
                  {d.body}
                </Typography>
                {Object.entries(d.inputs).map(([k, v]) => (
                  <div key={k}>
                    {labels[k]} · {v}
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
  const [selected, setSelected] = useState("basic");
  const [draft, setDraft] = useState(basic);
  const [nickname, setNickname] = useState("");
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
    const start = el?.selectionStart ?? draft[field].length,
      end = el?.selectionEnd ?? start;
    update(
      field,
      draft[field].slice(0, start) + token(key) + draft[field].slice(end),
    );
    requestAnimationFrame(() => {
      el?.focus();
      el?.setSelectionRange(
        start + token(key).length,
        start + token(key).length,
      );
    });
  }
  function update(field: keyof Draft, value: string | boolean) {
    setDraft({ ...draft, [field]: value });
    setError("");
    setNotice("");
  }
  const text = draft.title + "\n" + draft.body;
  const required = inputKeys.filter((k) => text.includes(token(k)));
  const invalid = /[{}]/.test(
    Object.keys(labels).reduce((s, k) => s.replaceAll(token(k), ""), text),
  );
  const missing =
    !draft.name.trim() ||
    !draft.title.trim() ||
    !draft.body.trim() ||
    invalid ||
    (!templates && required.some((k) => !draft.inputs[k]?.trim()));
  function review(test: boolean) {
    run(async () => {
      const data = {
        ...draft,
        inputs: Object.fromEntries(required.map((k) => [k, draft.inputs[k]])),
        testNickname: test ? nickname.trim() : "",
      };
      const result = await post<Review>("review", data);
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
            label="개발 환경"
            color="info"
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
        !error && <CircularProgress />
      ) : listing ? (
        <Stack spacing={2}>
          {!items.length && (
            <Card sx={panel}>
              <Typography variant="h6">저장한 템플릿이 없습니다.</Typography>
              <Button onClick={() => open({ id: null, draft: basic })}>
                연말결산 예시로 시작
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
                <Typography sx={{ mt: 1 }}>{t.draft.title}</Typography>
                <Typography color="text.secondary">{t.draft.body}</Typography>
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
                    발송 작성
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
              <Typography variant="h6">메시지 작성</Typography>
              {!templates && (
                <TextField
                  select
                  label="템플릿"
                  value={selected}
                  onChange={(e) => {
                    const id = e.target.value;
                    setSelected(id);
                    setDraft(
                      items.find((t) => String(t.id) === id)?.draft ??
                        (id === "basic" ? basic : blank),
                    );
                    setError("");
                  }}
                  helperText="여기서 수정한 내용은 원본에 반영되지 않습니다."
                >
                  <MenuItem value="basic">연말결산 기본 문구</MenuItem>
                  <MenuItem value="custom">직접 작성</MenuItem>
                  {items
                    .filter((t) => t.draft.active)
                    .map((t) => (
                      <MenuItem key={t.id} value={String(t.id)}>
                        {t.draft.name}
                      </MenuItem>
                    ))}
                </TextField>
              )}
              <TextField
                label={templates ? "템플릿 이름" : "캠페인 이름"}
                required
                value={draft.name}
                onChange={(e) => update("name", e.target.value)}
              />
              <TextField
                label="제목"
                required
                inputRef={heading}
                value={draft.title}
                onFocus={() => setFocus("title")}
                onChange={(e) => update("title", e.target.value)}
              />
              <TextField
                label="본문"
                required
                multiline
                minRows={3}
                inputRef={body}
                value={draft.body}
                onFocus={() => setFocus("body")}
                onChange={(e) => update("body", e.target.value)}
              />
              {invalid && (
                <Alert severity="error">
                  변수 이름과 중괄호를 확인해 주세요.
                </Alert>
              )}
              {[Object.keys(samples), inputKeys].map((keys, i) => (
                <Stack key={i} spacing={1}>
                  <Typography variant="subtitle2">
                    {i ? "발송자가 입력" : "자동 적용"} ·{" "}
                    {focus === "title" ? "제목" : "본문"}에 삽입
                  </Typography>
                  <Box sx={{ display: "flex", gap: 1, flexWrap: "wrap" }}>
                    {keys.map((k) => (
                      <Chip
                        key={k}
                        label={"+ " + labels[k]}
                        onClick={() => insert(k)}
                        variant="outlined"
                        color="primary"
                      />
                    ))}
                  </Box>
                </Stack>
              ))}
              {!templates &&
                required.map((k) => (
                  <TextField
                    key={k}
                    required
                    label={labels[k]}
                    value={draft.inputs[k] ?? ""}
                    onChange={(e) =>
                      setDraft({
                        ...draft,
                        inputs: { ...draft.inputs, [k]: e.target.value },
                      })
                    }
                  />
                ))}
              {templates && (
                <FormControlLabel
                  control={
                    <Switch
                      checked={draft.active}
                      onChange={(e) => update("active", e.target.checked)}
                    />
                  }
                  label="발송 화면에서 사용"
                />
              )}
            </Stack>
          </Card>
          <Stack spacing={2}>
            <Card sx={panel}>
              <Stack spacing={2.5}>
                <Preview draft={draft} />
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
                        2026 리캡 대상 회원
                      </Typography>
                      <Typography color="text.secondary">
                        장소 5곳 이상 저장 · 알림 허용 · 활성 기기 보유
                        <br />
                        이미 발송한 회원은 제외합니다.
                      </Typography>
                    </Stack>
                    <Button
                      variant="contained"
                      disabled={busy || missing}
                      onClick={() => review(false)}
                    >
                      대상 확인 및 발송 검토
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
                    helperText="리캡이 있는 개발 계정 한 명에게만 보냅니다."
                  />
                  <Button
                    variant="outlined"
                    disabled={busy || missing || !nickname.trim()}
                    onClick={() => review(true)}
                  >
                    테스트 발송 검토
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
              {confirm.draft.testNickname ? "테스트 발송" : "리캡 발송"} 최종
              확인
            </DialogTitle>
            <DialogContent>
              <Stack spacing={2}>
                <Alert severity={confirm.review.devices ? "warning" : "info"}>
                  개발 환경 · {confirm.draft.testNickname || "2026 리캡 대상"} ·{" "}
                  {confirm.review.members}명 / {confirm.review.devices}대<br />
                  {confirm.review.devices
                    ? "실제 기기에 전달되며 취소할 수 없습니다."
                    : "발송 가능한 대상이 없습니다. 닉네임, 알림 설정 및 기존 발송 여부를 확인해 주세요."}
                </Alert>
                <Preview draft={confirm.draft} />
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
                disabled={busy || !confirm.review.devices}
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

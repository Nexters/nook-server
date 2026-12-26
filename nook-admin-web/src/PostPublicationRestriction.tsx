import { Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Stack, TextField } from "@mui/material";
import { useState } from "react";
import { useNotify } from "react-admin";
import { api } from "./api";

const restrictions = {
  PUBLIC_RESTRICTED: "공개 노출 제한",
  RIGHTS_BLOCKED: "권리자 요청으로 전체 차단",
  NONE: "제한 해제",
} as const;

type Restriction = keyof typeof restrictions;

export function PostPublicationRestriction({ instagramPostId }: { instagramPostId: string }) {
  const notify = useNotify();
  const [open, setOpen] = useState(false);
  const [restriction, setRestriction] = useState<Restriction>("PUBLIC_RESTRICTED");
  const [reason, setReason] = useState("");
  const [saving, setSaving] = useState(false);

  const apply = async () => {
    setSaving(true);
    try {
      await api(`/instagram-posts/${encodeURIComponent(instagramPostId)}/publication-restriction`, {
        method: "PUT",
        body: JSON.stringify({ restriction, reason: reason.trim() }),
      });
      notify(`게시물에 '${restrictions[restriction]}' 조치를 적용했습니다.`, { type: "success" });
      setOpen(false);
      setReason("");
    } catch (error) {
      notify(error instanceof Error ? error.message : "공개 제한을 적용하지 못했습니다.", { type: "error" });
    } finally {
      setSaving(false);
    }
  };

  return <>
    <Button onClick={() => setOpen(true)}>공개 제한</Button>
    <Dialog open={open} onClose={saving ? undefined : () => setOpen(false)} fullWidth maxWidth="xs">
      <DialogTitle>게시물 공개 제한</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ pt: 1 }}>
          <TextField label="조치" select value={restriction}
            onChange={event => setRestriction(event.target.value as Restriction)} disabled={saving}>
            {Object.entries(restrictions).map(([value, label]) => (
              <MenuItem value={value} key={value}>{label}</MenuItem>
            ))}
          </TextField>
          <TextField label="조치 사유" value={reason} onChange={event => setReason(event.target.value)}
            multiline minRows={2} disabled={saving} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button disabled={saving} onClick={() => setOpen(false)}>취소</Button>
        <Button variant="contained" color={restriction === "RIGHTS_BLOCKED" ? "error" : "primary"}
          disabled={saving || !reason.trim() || reason.length > 500} onClick={() => { void apply(); }}>
          적용
        </Button>
      </DialogActions>
    </Dialog>
  </>;
}

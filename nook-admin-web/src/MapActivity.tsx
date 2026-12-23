import { Alert, Box, MenuItem, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography } from "@mui/material";
import { useState } from "react";
import { Loading } from "./AnalyticsActivity";
import { num, useAnalytics } from "./analyticsUi";

type MapActivityRow = { name: string; dimension: string | null; users: number; events: number };

const names: Record<string, string> = {
  MAP_TAB_OPEN: "지도 조회",
  PLACE_SHEET_OPEN: "장소 열기",
  SHARE_SHEET_OPEN: "공유 시도",
  EXTERNAL_MAP_OPEN: "외부 지도 이동 요청",
};

const dimensions: Record<string, string> = {
  POST: "게시물",
  ARCHIVE: "아카이브",
  NAVER: "네이버지도",
  KAKAO: "카카오맵",
  APPLE: "애플 지도",
};

export function MapActivity({ revision }: { revision: number }) {
  const [days, setDays] = useState(7);
  const result = useAnalytics<MapActivityRow[]>(`/map-activity?days=${days}`, revision);

  return <Box>
    <Stack direction="row" sx={{ justifyContent: "space-between", alignItems: "center", gap: 1, mb: 1 }}>
      <Box>
        <Typography variant="h6">지도·공유 행동</Typography>
        <Typography variant="caption" color="text.secondary">어제까지 완료된 한국 시간 기준</Typography>
      </Box>
      <TextField select size="small" label="집계 기간" value={days} onChange={event => setDays(Number(event.target.value))}>
        <MenuItem value={7}>최근 7일</MenuItem>
        <MenuItem value={30}>최근 30일</MenuItem>
      </TextField>
    </Stack>
    {result.error ? <Alert severity="error">{result.error}</Alert> : !result.data ? <Loading /> :
      <Table size="small" aria-label="지도·공유 행동 집계">
        <TableHead><TableRow>
          <TableCell>행동</TableCell><TableCell>대상</TableCell>
          <TableCell align="right">이용자 수</TableCell><TableCell align="right">횟수</TableCell>
        </TableRow></TableHead>
        <TableBody>{result.data.map(row => <TableRow key={`${row.name}:${row.dimension ?? ""}`}>
          <TableCell component="th" scope="row">{names[row.name] ?? row.name}</TableCell>
          <TableCell>{row.dimension ? dimensions[row.dimension] ?? row.dimension : "전체"}</TableCell>
          <TableCell align="right">{num.format(row.users)}</TableCell>
          <TableCell align="right">{num.format(row.events)}</TableCell>
        </TableRow>)}</TableBody>
      </Table>}
  </Box>;
}

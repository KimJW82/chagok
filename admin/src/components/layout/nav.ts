import {
  IconCalendarCheck,
  IconCar,
  IconFileSpreadsheet,
  IconRoute,
  IconSettings,
  IconUsers,
  type Icon,
} from "@tabler/icons-react";

export const NAV: Array<{ to: string; label: string; icon: Icon }> = [
  { to: "/", label: "이번 달 마감", icon: IconCalendarCheck },
  { to: "/trips", label: "운행", icon: IconRoute },
  { to: "/vehicles", label: "차량", icon: IconCar },
  { to: "/drivers", label: "운전자", icon: IconUsers },
  { to: "/export", label: "엑셀", icon: IconFileSpreadsheet },
  { to: "/settings", label: "설정", icon: IconSettings },
];

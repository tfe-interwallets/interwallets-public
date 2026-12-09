import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import { cn } from "@/lib/utils";

export function AccountAvatar({
  className,
  name = "InterWallets",
}: {
  className?: string;
  name?: string;
}) {
  const initials = name
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase() ?? "")
    .join("");

  return (
    <Avatar
      aria-hidden="true"
      className={cn("size-7.5 text-[11px] after:hidden", className)}
    >
      <AvatarFallback className="bg-success text-[length:inherit] font-medium text-success-foreground">
        {initials || "IW"}
      </AvatarFallback>
    </Avatar>
  );
}

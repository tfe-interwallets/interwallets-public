import { Avatar, AvatarFallback } from "@/components/ui/avatar";
import { cn } from "@/lib/utils";

export function AccountAvatar({ className }: { className?: string }) {
  return (
    <Avatar
      aria-hidden="true"
      className={cn("size-7.5 text-[11px] after:hidden", className)}
    >
      <AvatarFallback className="bg-success text-[length:inherit] font-medium text-success-foreground">
        LT
      </AvatarFallback>
    </Avatar>
  );
}

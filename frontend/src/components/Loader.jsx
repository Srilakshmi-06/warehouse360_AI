import { LoaderCircle } from "lucide-react";

export default function Loader() {
  return (
    <div className="min-h-80 flex flex-col items-center
                    justify-center gap-3">

      <LoaderCircle
        size={38}
        className="animate-spin text-blue-600"
      />

      <p className="text-slate-500 text-sm">
        Loading warehouse data...
      </p>

    </div>
  );
}
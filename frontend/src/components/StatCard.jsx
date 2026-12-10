const colors = {
  blue: "bg-blue-100 text-blue-600",
  purple: "bg-purple-100 text-purple-600",
  green: "bg-emerald-100 text-emerald-600",
  orange: "bg-orange-100 text-orange-600",
  red: "bg-red-100 text-red-600",
  cyan: "bg-cyan-100 text-cyan-600"
};

export default function StatCard({
  title,
  value,
  icon: Icon,
  color = "blue",
  subtitle
}) {
  return (
    <div className="bg-white rounded-xl border border-slate-200
                    p-5 shadow-sm hover:shadow-md transition-shadow">

      <div className="flex justify-between items-center">

        <p className="text-sm font-medium text-slate-500">
          {title}
        </p>

        <div className={`p-3 rounded-xl ${colors[color]}`}>
          <Icon size={22} />
        </div>

      </div>

      <h2 className="mt-3 text-2xl font-bold text-slate-900
                     break-words">
        {value}
      </h2>

      <p className="mt-2 text-xs text-slate-400">
        {subtitle}
      </p>

    </div>
  );
}
import { Helmet } from 'react-helmet-async';
import { Link } from 'react-router-dom';
import { ArrowLeft, MapPin, Globe } from 'lucide-react';
import { AuroraBackground } from '../components/AuroraBackground';
import { Footer } from '../components/Footer';
import { MAP_TILE_CONFIG, PROVIDER_DEFINITIONS } from '../config/mapConfig';

export const Credits = () => {
  const activeLinks = MAP_TILE_CONFIG.links || [];

  return (
    <>
      <Helmet>
        <title>Credits - GoldenHour</title>
        <meta
          name="description"
          content="Map data attributions and basemap contributor credits for GoldenHour."
        />
      </Helmet>

      <div className="min-h-screen flex flex-col">
        <AuroraBackground />
        <div className="relative z-10 flex-1 container mx-auto px-4 py-12 max-w-3xl space-y-6">
          <Link
            to="/faq"
            className="inline-flex items-center gap-2 text-sm text-white/60 hover:text-white transition-colors"
          >
            <ArrowLeft className="w-4 h-4" />
            Back to FAQ
          </Link>

          <div className="glass p-8 rounded-4xl border border-white/10 space-y-6">
            <div className="flex items-center gap-3">
              <div className="p-3 rounded-2xl bg-gold/15 text-gold">
                <Globe className="w-6 h-6" />
              </div>
              <div>
                <h1 className="text-3xl font-bold">Map Credits &amp; Attributions</h1>
                <p className="text-sm text-white/60">
                  Geographic data and basemap services used to connect donors and hospitals.
                </p>
              </div>
            </div>

            <div className="p-5 rounded-3xl bg-white/5 border border-white/10 space-y-3">
              <div className="flex items-center gap-2 text-xs uppercase tracking-wider text-gold font-semibold">
                <MapPin className="w-4 h-4" />
                <span>Active Basemap Attribution</span>
              </div>
              <p className="text-base font-medium text-white">
                {MAP_TILE_CONFIG.attribution}
              </p>
              <div className="flex flex-wrap gap-3 text-sm">
                {activeLinks.map((lnk) => (
                  <a
                    key={lnk.href}
                    href={lnk.href}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="underline text-white/80 hover:text-white"
                  >
                    {lnk.label}
                  </a>
                ))}
              </div>
            </div>

            <div className="space-y-4">
              <h2 className="text-lg font-semibold text-white">Basemap &amp; Data Contributors</h2>
              <div className="space-y-3 text-sm text-white/75">
                <div className="p-4 rounded-2xl bg-white/5 border border-white/10">
                  <p className="font-semibold text-white">OpenStreetMap Contributors</p>
                  <p className="text-xs text-white/60 mt-1">
                    Map data is copyright OpenStreetMap contributors and available under the Open Database License (ODbL).
                  </p>
                  <a
                    href="https://www.openstreetmap.org/copyright"
                    target="_blank"
                    rel="noopener noreferrer"
                    className="inline-block mt-2 text-xs underline text-gold hover:text-white"
                  >
                    https://www.openstreetmap.org/copyright
                  </a>
                </div>

                {['maptiler', 'stadia', 'geoapify'].map((pid) => {
                  const def = PROVIDER_DEFINITIONS[pid];
                  return (
                    <div key={pid} className="p-4 rounded-2xl bg-white/5 border border-white/10">
                      <p className="font-semibold text-white">{def.label}</p>
                      <p className="text-xs text-white/70 mt-1">{def.attribution}</p>
                      <div className="flex flex-wrap gap-3 mt-2 text-xs">
                        {def.links.map((lnk) => (
                          <a
                            key={lnk.href}
                            href={lnk.href}
                            target="_blank"
                            rel="noopener noreferrer"
                            className="underline text-white/70 hover:text-white"
                          >
                            {lnk.label}
                          </a>
                        ))}
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          </div>
        </div>
        <Footer />
      </div>
    </>
  );
};

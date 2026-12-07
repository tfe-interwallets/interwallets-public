"use client";

import { useEffect, useState, useSyncExternalStore } from "react";
import Image from "next/image";
import { Pause, Play } from "lucide-react";
import { A11y, Autoplay } from "swiper/modules";
import { Swiper, SwiperSlide } from "swiper/react";
import type { Swiper as SwiperInstance } from "swiper";

import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { slides } from "../_data/slides";
import "swiper/css";

const captionInsets = "left-51.5 right-6 lg:inset-x-[9%]";

function subscribeMedia(notify: () => void) {
  const queries = [
    matchMedia("(min-width: 48rem)"),
    matchMedia("(prefers-reduced-motion: reduce)"),
  ];

  queries.forEach((query) => query.addEventListener("change", notify));

  return () =>
    queries.forEach((query) => query.removeEventListener("change", notify));
}

const desktopOrTablet = () => matchMedia("(min-width: 48rem)").matches;
const prefersReducedMotion = () =>
  matchMedia("(prefers-reduced-motion: reduce)").matches;
const serverDefault = () => false;

export function AccessCarousel() {
  const visible = useSyncExternalStore(
    subscribeMedia,
    desktopOrTablet,
    serverDefault,
  );
  const reduced = useSyncExternalStore(
    subscribeMedia,
    prefersReducedMotion,
    serverDefault,
  );
  const [swiper, setSwiper] = useState<SwiperInstance | null>(null);
  const [active, setActive] = useState(0);
  const [paused, setPaused] = useState(false);
  const playing = !paused && !reduced;

  useEffect(() => {
    if (!swiper || swiper.destroyed) {
      return;
    }

    if (playing && visible) {
      swiper.autoplay.start();
    } else {
      swiper.autoplay.stop();
    }
  }, [playing, swiper, visible]);

  if (!visible) return null;

  return (
    <section
      className={cn(
        "relative isolate row-start-3 min-w-0 overflow-hidden rounded-[24px] bg-accent",
        "md:max-lg:h-53 lg:col-start-2 lg:row-span-3 lg:row-start-1 lg:min-h-165 lg:rounded-[32px]",
      )}
      aria-label="Conocé Interwallets"
      aria-roledescription="carrusel"
      onFocusCapture={(e) => {
        if (e.target.matches(":focus-visible")) setPaused(true);
      }}
    >
      <Swiper
        modules={[A11y, Autoplay]}
        onSwiper={setSwiper}
        initialSlide={active}
        rewind
        speed={reduced ? 0 : 240}
        autoplay={{ enabled: false, delay: 6000, disableOnInteraction: false }}
        a11y={{
          slideRole: "group",
          slideLabelMessage: "{{index}} de {{slidesLength}}",
          wrapperLiveRegion: false,
        }}
        onSlideChange={(instance) => setActive(instance.realIndex)}
        onTouchStart={() => setPaused(true)}
        className="h-full"
      >
        {slides.map((slide, index) => (
          <SwiperSlide key={slide.illustration} aria-hidden={active !== index}>
            <div
              className={cn(
                "absolute top-1/2 left-5.5 h-36 w-40 -translate-y-1/2",
                "lg:top-[44%] lg:left-1/2 lg:h-[41.5%] lg:w-[min(445px,78%)] lg:-translate-x-1/2",
                "lg:[@media(max-height:47rem)]:top-[38%]",
              )}
            >
              <Image
                src={`/illustrations/${slide.illustration}`}
                alt=""
                fill
                unoptimized
                loading={index === 0 ? "eager" : "lazy"}
                className="object-contain"
              />
            </div>

            <div
              className={cn(
                captionInsets,
                "absolute top-7 lg:top-[70%] lg:[@media(max-height:47rem)]:top-[65%]",
              )}
            >
              <h2 className="text-[21px] leading-6.75 font-semibold tracking-[-0.45px] lg:text-[clamp(28px,2.5vw,36px)] lg:leading-[1.3] lg:tracking-[-1.25px]">
                {slide.title}
              </h2>
              <p className="mt-1.5 text-sm leading-5 text-muted-foreground lg:mt-3 lg:text-[17px] lg:leading-6.25">
                {slide.description}
              </p>
            </div>
          </SwiperSlide>
        ))}
      </Swiper>

      <div
        className={cn(
          captionInsets,
          "absolute bottom-2.5 z-10 flex items-center justify-between lg:bottom-8.75",
        )}
      >
        <div className="flex">
          {slides.map((slide, index) => (
            <Button
              key={slide.title}
              type="button"
              variant="ghost"
              size="icon"
              aria-label={`Ir a ${slide.title}`}
              aria-current={active === index ? "true" : undefined}
              onClick={() => {
                setPaused(true);
                swiper?.slideTo(index);
              }}
              className="h-11 w-7.5 rounded-full hover:bg-transparent"
            >
              <span
                aria-hidden
                className={
                  active === index
                    ? "h-1.75 w-6 rounded-full bg-foreground"
                    : "size-1.75 rounded-full bg-[#928666]"
                }
              />
            </Button>
          ))}
        </div>
        <Button
          type="button"
          variant="ghost"
          size="icon"
          aria-label={playing ? "Pausar reproducción" : "Reanudar reproducción"}
          disabled={reduced}
          onClick={() => setPaused(playing)}
          className="size-11 rounded-full bg-white/55 hover:bg-white/80"
        >
          {playing ? (
            <Pause className="size-4.5" />
          ) : (
            <Play className="size-4.5" />
          )}
        </Button>
      </div>
      <span className="sr-only" aria-live={playing ? "off" : "polite"}>
        {slides[active].title}
      </span>
    </section>
  );
}

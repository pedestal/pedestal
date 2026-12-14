; Copyright 2026 Nubank NA

; The use and distribution terms for this software are covered by the
; Eclipse Public License 1.0 (http://opensource.org/licenses/eclipse-1.0)
; which can be found in the file epl-v10.html at the root of this distribution.
;
; By using this software in any fashion, you are agreeing to be bound by
; the terms of this license.
;
; You must not remove this notice, or any other, from this software.

(ns io.pedestal.http.response-headers-test
  "Response headers through the Servlet API: a header whose value is nil is left out, and the rest of the
  response is sent as is. Each case runs through the mock servlet objects and through a real Jetty connector."
  (:require [clojure.test :refer [deftest is testing]]
            [clj-http.client :as http]
            [io.pedestal.connector :as conn]
            [io.pedestal.http.jetty :as jetty]
            [io.pedestal.interceptor :refer [interceptor]]
            [io.pedestal.servlet-support :as servlet-support])
  (:import (java.net ServerSocket)))

(def ^:private port
  "A free port, so that this test doesn't depend on a port that another test or process uses."
  (with-open [socket (ServerSocket. 0)]
    (.getLocalPort socket)))

(def ^:private handler
  (interceptor
    {:name  ::handler
     :enter (fn [context]
              (assoc context :response {:status  404
                                        :headers {"Content-Type"   "text/plain"
                                                  "Content-Length" nil
                                                  "X-Present"      "yes"
                                                  "X-Nil"          nil}
                                        :body    "Not here"}))}))

(def ^:private connector-map
  (-> (conn/default-connector-map port)
      (conn/with-interceptor handler)))

(defn ^:private check-response
  [response]
  (is (= 404 (:status response)))
  (is (= "Not here" (:body response)))
  (is (= "yes" (get-in response [:headers "X-Present"])))
  (is (not (contains? (:headers response) "X-Nil"))))

(deftest nil-header-value-is-left-out-through-the-mock
  (doseq [servlet-kind [:connector-servlet :fn-servlet]]
    (testing servlet-kind
      (let [servlet (servlet-support/create-servlet connector-map {:servlet servlet-kind})]
        (check-response (servlet-support/response-for servlet :get "/"))))))

(deftest nil-header-value-is-left-out-through-jetty
  (let [connector (jetty/create-connector connector-map nil)]
    (try
      (conn/start! connector)
      (check-response (http/get (str "http://localhost:" port "/") {:throw-exceptions false}))
      (finally
        (conn/stop! connector)))))
